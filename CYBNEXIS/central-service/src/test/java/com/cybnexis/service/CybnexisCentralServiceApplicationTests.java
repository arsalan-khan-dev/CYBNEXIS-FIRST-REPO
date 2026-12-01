package com.cybnexis.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.context.ApplicationContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.cybnexis.service.organization.OrganizationContextProvider;
import com.cybnexis.service.organization.OrganizationContextUnavailableException;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.profiles.active=test", "server.port=0"})
@AutoConfigureMockMvc
@Import(TestOnlyEndpointSecurityConfiguration.class)
class CybnexisCentralServiceApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Environment environment;

    @Autowired
    private OrganizationContextProvider organizationContextProvider;

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void contextStarts() {
        assertThat(environment.getProperty("spring.application.name"))
                .isEqualTo("cybnexis-central-service");
    }

    @Test
    void livenessEndpointReturnsUpAndCorrelationId() throws Exception {
        mockMvc.perform(get("/api/v1/health/live")
                        .header("X-Correlation-ID", "e2e-live-1"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", "e2e-live-1"))
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void readinessEndpointReportsAvailableH2Database() throws Exception {
        mockMvc.perform(get("/api/v1/health/ready"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"))
                .andExpect(jsonPath("$.database").value("UP"));
    }

    @Test
    void unknownApiIsDeniedByDefault() throws Exception {
        mockMvc.perform(get("/api/v1/not-found")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.error.correlationId").exists())
                .andExpect(header().exists("X-Correlation-ID"));
    }

    @Test
    void gracefulShutdownIsConfigured() {
        assertThat(environment.getProperty("server.shutdown")).isEqualTo("graceful");
        assertThat(environment.getProperty("spring.lifecycle.timeout-per-shutdown-phase"))
                .isEqualTo("20s");
    }

    @Test
    void protectedOperationsRejectRequestsWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/protected-unimplemented")
                        .header("X-Organization-ID", "attacker-org")
                        .header("X-Role", "PLATFORM_ADMIN"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.error.correlationId").exists());
    }

    @Test
    void currentIdentityEndpointRemainsClosedWhenOidcIsNotConfigured() throws Exception {
        mockMvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHORIZED"));
    }

    @Test
    void protectedOperationsRemainDeniedForAuthenticatedIdentityByDefault() throws Exception {
        mockMvc.perform(get("/api/v1/protected-unimplemented")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"));
    }

    @Test
    void missingTrustedContextFailsClosedWithSafeServiceError() throws Exception {
        mockMvc.perform(get("/api/v1/test/missing-organization-context")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code")
                        .value("ORGANIZATION_CONTEXT_UNAVAILABLE"))
                .andExpect(jsonPath("$.error.message")
                        .value("The service cannot process this request at this time."));
    }

    @Test
    void applicationDoesNotCreateGeneratedDefaultCredentials() {
        assertThat(applicationContext.getBeansOfType(UserDetailsService.class)).isEmpty();
    }

    @Test
    void clientOrganizationCannotOverrideConfiguredDeployment() throws Exception {
        mockMvc.perform(get("/api/v1/test/organization-context")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .header("X-Organization-ID", "attacker-org")
                        .header("X-Correlation-ID", "org-context-test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deploymentId").value("local-dev"))
                .andExpect(jsonPath("$.correlationId").value("org-context-test"));
        assertThatThrownBy(organizationContextProvider::requireCurrent)
                .isInstanceOf(OrganizationContextUnavailableException.class);
    }

    @Test
    void authenticatedButUnauthorizedRoleReceivesForbidden() throws Exception {
        mockMvc.perform(get("/api/v1/test/platform-admin")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.error.message")
                        .value("The authenticated identity is not permitted to access this resource."));
    }

    @Test
    void platformAdminRoleCanPassMethodAuthorization() throws Exception {
        mockMvc.perform(get("/api/v1/test/platform-admin")
                        .with(SecurityMockMvcRequestPostProcessors.user("platform-admin")
                                .roles("PLATFORM_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("allowed"));
    }

    @Test
    void concurrentRequestsKeepTheirOwnOrganizationRequestContext() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(4);
        try {
            List<Future<MvcResult>> requests = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                final String correlationId = "parallel-" + i;
                requests.add(executor.submit(() -> mockMvc.perform(
                                get("/api/v1/test/organization-context")
                                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                                .roles("SECURITY_ANALYST"))
                                        .header("X-Correlation-ID", correlationId)
                                        .header("X-Organization-ID", "spoofed-" + correlationId))
                        .andReturn()));
            }

            for (int i = 0; i < requests.size(); i++) {
                MvcResult result = requests.get(i).get();
                assertThat(result.getResponse().getStatus()).isEqualTo(200);
                assertThat(result.getResponse().getContentAsString())
                        .contains("\"deploymentId\":\"local-dev\"")
                        .contains("\"correlationId\":\"parallel-" + i + "\"");
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
