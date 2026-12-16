package com.cybnexis.service.auth;

import com.cybnexis.service.TestOnlyEndpointSecurityConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.profiles.active=test",
        "server.port=0",
        "cybnexis.security.oidc.enabled=true",
        "cybnexis.security.oidc.issuer-uri=https://issuer.example.test",
        "cybnexis.security.oidc.jwk-set-uri=https://issuer.example.test/jwks",
        "cybnexis.security.oidc.audience=cybnexis-central-service"
})
@AutoConfigureMockMvc
@Import({TestOnlyEndpointSecurityConfiguration.class, OidcTestDecoderConfiguration.class})
class OidcAuthenticationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void validTokenReturnsOnlySubjectAndMappedInternalRoles() throws Exception {
        String token = OidcTestTokens.valid(List.of("SECURITY_ANALYST", "UNKNOWN_ROLE"));

        mockMvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Role", "PLATFORM_ADMIN")
                        .header("X-Organization-ID", "untrusted-org"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("operator-123"))
                .andExpect(jsonPath("$.roles").isArray())
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0]").value("SECURITY_ANALYST"))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void tokenClaimsAndClientHeadersCannotReplaceDeploymentContext() throws Exception {
        String token = OidcTestTokens.valid(List.of("SECURITY_ANALYST"));

        mockMvc.perform(get("/api/v1/test/organization-context")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Organization-ID", "header-org")
                        .header("X-Correlation-ID", "oidc-org-context"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deploymentId").value("local-dev"))
                .andExpect(jsonPath("$.correlationId").value("oidc-org-context"));
    }

    @Test
    void jwtRoleMappingDrivesLeastPrivilegePermissionChecks() throws Exception {
        String analystToken = OidcTestTokens.valid(List.of("SECURITY_ANALYST"));
        String adminToken = OidcTestTokens.valid(List.of("PLATFORM_ADMIN"));

        mockMvc.perform(get("/api/v1/test/user-admin")
                        .header("Authorization", "Bearer " + analystToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));

        mockMvc.perform(get("/api/v1/test/user-admin")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("allowed"));
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        Instant now = Instant.now();
        reject(OidcTestTokens.sign(OidcTestTokens.ISSUER, "operator-123",
                List.of(OidcTestTokens.AUDIENCE), now.minusSeconds(300),
                now.minusSeconds(60), List.of("PLATFORM_ADMIN"), OidcTestTokens.SIGNING_KEY));
    }

    @Test
    void wrongIssuerIsRejected() throws Exception {
        Instant now = Instant.now();
        reject(OidcTestTokens.sign("https://untrusted.example.test", "operator-123",
                List.of(OidcTestTokens.AUDIENCE), now.minusSeconds(5),
                now.plusSeconds(300), List.of("PLATFORM_ADMIN"), OidcTestTokens.SIGNING_KEY));
    }

    @Test
    void wrongAudienceIsRejected() throws Exception {
        Instant now = Instant.now();
        reject(OidcTestTokens.sign(OidcTestTokens.ISSUER, "operator-123",
                List.of("another-service"), now.minusSeconds(5),
                now.plusSeconds(300), List.of("PLATFORM_ADMIN"), OidcTestTokens.SIGNING_KEY));
    }

    @Test
    void invalidSignatureIsRejected() throws Exception {
        Instant now = Instant.now();
        reject(OidcTestTokens.sign(OidcTestTokens.ISSUER, "operator-123",
                List.of(OidcTestTokens.AUDIENCE), now.minusSeconds(5),
                now.plusSeconds(300), List.of("PLATFORM_ADMIN"),
                OidcTestTokens.OTHER_SIGNING_KEY));
    }

    @Test
    void missingRequiredSubjectOrExpirationIsRejected() throws Exception {
        Instant now = Instant.now();
        reject(OidcTestTokens.sign(OidcTestTokens.ISSUER, null,
                List.of(OidcTestTokens.AUDIENCE), now.minusSeconds(5),
                now.plusSeconds(300), null, OidcTestTokens.SIGNING_KEY));
        reject(OidcTestTokens.sign(OidcTestTokens.ISSUER, "operator-123",
                List.of(OidcTestTokens.AUDIENCE), now.minusSeconds(5),
                null, null, OidcTestTokens.SIGNING_KEY));
    }

    @Test
    void malformedTokenIsRejectedWithoutDetails() throws Exception {
        reject("not-a-jwt");
    }

    @Test
    void logoutCutsOffPreviouslyIssuedAccessToken() throws Exception {
        Instant now = Instant.now();
        String oldToken = OidcTestTokens.sign(
                OidcTestTokens.ISSUER, "logout-operator",
                List.of(OidcTestTokens.AUDIENCE), now.minusSeconds(5),
                now.plusSeconds(300), List.of("SECURITY_ANALYST"),
                OidcTestTokens.SIGNING_KEY);

        mockMvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + oldToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + oldToken))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + oldToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthRemainsPublicWithOidcEnabled() throws Exception {
        mockMvc.perform(get("/api/v1/health/live"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void insufficientServerRoleReturnsSafeForbiddenError() throws Exception {
        mockMvc.perform(get("/api/v1/test/user-admin")
                        .with(user("analyst").roles("SECURITY_ANALYST")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    private void reject(String token) throws Exception {
        mockMvc.perform(get("/api/v1/me")
                        .header("Authorization", "Bearer " + token)
                        .header("X-Correlation-ID", "invalid-token-check"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"))
                .andExpect(header().string("X-Correlation-ID", "invalid-token-check"))
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.error.message")
                        .value("Authentication is required to access this resource."))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString(token))));
    }
}
