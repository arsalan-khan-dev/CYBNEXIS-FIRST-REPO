package com.cybnexis.service.auth;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionAuthorizationTests {

    private final PermissionAuthorization authorization = new PermissionAuthorization();

    @Test
    void appliesLeastPrivilegeRolePermissions() {
        TestingAuthenticationToken analyst =
                new TestingAuthenticationToken("analyst", "unused", "ROLE_SECURITY_ANALYST");

        assertThat(authorization.has(analyst, CentralPermission.INCIDENT_WRITE)).isTrue();
        assertThat(authorization.has(analyst, CentralPermission.USER_ADMIN)).isFalse();
    }

    @Test
    void deniesMissingUnknownAndUnauthenticatedAuthorities() {
        TestingAuthenticationToken unauthenticated =
                new TestingAuthenticationToken("user", "unused");
        TestingAuthenticationToken unknownRole =
                new TestingAuthenticationToken("user", "unused", "ROLE_UNKNOWN");

        assertThat(authorization.has(null, CentralPermission.EVENT_READ)).isFalse();
        assertThat(authorization.has(unauthenticated, CentralPermission.EVENT_READ)).isFalse();
        assertThat(authorization.has(unknownRole, CentralPermission.EVENT_READ)).isFalse();
    }
}
