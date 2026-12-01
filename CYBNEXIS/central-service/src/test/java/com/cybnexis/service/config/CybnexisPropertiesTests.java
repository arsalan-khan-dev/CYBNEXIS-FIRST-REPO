package com.cybnexis.service.config;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.util.List;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class CybnexisPropertiesTests {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void validDeploymentIdIsAccepted() {
        CybnexisProperties properties = new CybnexisProperties();
        properties.getDeployment().setId("hotel-123");

        Set<ConstraintViolation<CybnexisProperties.Deployment>> violations =
                validator.validate(properties.getDeployment());

        assertThat(violations).isEmpty();
    }

    @Test
    void invalidDeploymentIdIsRejected() {
        CybnexisProperties properties = new CybnexisProperties();
        properties.getDeployment().setId("hotel deployment!");

        Set<ConstraintViolation<CybnexisProperties.Deployment>> violations =
                validator.validate(properties.getDeployment());

        assertThat(violations).isNotEmpty();
    }

    @Test
    void blankDeploymentIdIsRejected() {
        CybnexisProperties properties = new CybnexisProperties();
        properties.getDeployment().setId(" ");

        Set<ConstraintViolation<CybnexisProperties.Deployment>> violations =
                validator.validate(properties.getDeployment());

        assertThat(violations).isNotEmpty();
    }

    @Test
    void realCollectorPolicyIsRejectedEvenWithExporterScopes() {
        CybnexisProperties properties = new CybnexisProperties();
        CybnexisProperties.CollectorProvenancePolicy policy =
                new CybnexisProperties.CollectorProvenancePolicy();
        policy.setCollectorId("ipfix-router");
        policy.setDeploymentId(properties.getDeployment().getId());
        policy.setProtocol(
                com.cybnexis.service.event.EventIngestionProtocol.IPFIX);
        policy.setProvenance(
                com.cybnexis.service.api.v1.event.TelemetryProvenance.REAL);
        properties.getTelemetry().getProvenance().setPolicies(List.of(policy));

        policy.setExporterIdentities(List.of("router-a"));
        policy.setExporterAddresses(List.of("192.0.2.10"));

        assertThat(validator.validate(properties))
                .anyMatch(violation -> violation.getMessage()
                        .contains("must not claim unauthenticated REAL sources"));
    }
}
