package com.cybnexis.service.organization;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class OrganizationContextProbeController {

    private final OrganizationContextProvider contextProvider;

    public OrganizationContextProbeController(OrganizationContextProvider contextProvider) {
        this.contextProvider = contextProvider;
    }

    @GetMapping("/api/v1/test/organization-context")
    Map<String, String> organizationContext() {
        OrganizationContext context = contextProvider.requireCurrent();
        return Map.of(
                "deploymentId", context.deploymentId(),
                "correlationId", context.correlationId()
        );
    }

    @GetMapping("/api/v1/test/missing-organization-context")
    ResponseEntity<Map<String, String>> missingOrganizationContext(
            HttpServletRequest request) {
        request.removeAttribute(OrganizationContextProvider.REQUEST_ATTRIBUTE);
        contextProvider.requireCurrent();
        return ResponseEntity.status(HttpStatus.OK).body(Map.of("status", "unexpected"));
    }

    @GetMapping("/api/v1/test/platform-admin")
    @PreAuthorize("hasAuthority('ROLE_PLATFORM_ADMIN')")
    Map<String, String> platformAdminOperation() {
        return Map.of("status", "allowed");
    }

    @GetMapping("/api/v1/test/user-admin")
    @PreAuthorize("@permissionAuthorization.has(authentication, "
            + "T(com.cybnexis.service.auth.CentralPermission).USER_ADMIN)")
    Map<String, String> userAdminOperation() {
        return Map.of("status", "allowed");
    }
}
