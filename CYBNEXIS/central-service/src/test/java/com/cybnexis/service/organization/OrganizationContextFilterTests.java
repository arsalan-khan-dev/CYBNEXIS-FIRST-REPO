package com.cybnexis.service.organization;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrganizationContextFilterTests {

    private final OrganizationContextProvider contextProvider =
            new OrganizationContextProvider();

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void establishesTrustedContextAndRemovesItAfterRequest() throws Exception {
        OrganizationContextFilter filter =
                new OrganizationContextFilter(new DeploymentIdentity("configured-org"));
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Organization-ID", "attacker-org");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));

        FilterChain chain = (req, res) -> {
            OrganizationContext context = contextProvider.requireCurrent();
            assertThat(context.deploymentId()).isEqualTo("configured-org");
        };
        filter.doFilter(request, response, chain);

        assertThat(request.getAttribute(OrganizationContextProvider.REQUEST_ATTRIBUTE)).isNull();
        assertThatThrownBy(contextProvider::requireCurrent)
                .isInstanceOf(OrganizationContextUnavailableException.class);
    }

    @Test
    void missingRequestContextIsRejected() {
        assertThatThrownBy(contextProvider::requireCurrent)
                .isInstanceOf(OrganizationContextUnavailableException.class);
    }
}
