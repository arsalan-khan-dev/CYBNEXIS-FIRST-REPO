package com.cybnexis.service.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.profiles.active=test",
        "server.port=0",
        "spring.datasource.url=jdbc:h2:mem:collector-route-security;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "cybnexis.deployment.id=collector-route-security",
        "cybnexis.security.oidc.enabled=false"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class CollectorRouteAuthorizationTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void authenticatedDesktopRoleCannotUseCollectorIngestionRoute()
            throws Exception {
        mockMvc.perform(post("/api/v1/collector/ipfix/batches")
                        .with(user("desktop-user").authorities(
                                new SimpleGrantedAuthority("ROLE_READ_ONLY_AUDITOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void collectorIngestionRouteStillRequiresAuthentication()
            throws Exception {
        mockMvc.perform(post("/api/v1/collector/ipfix/batches")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
