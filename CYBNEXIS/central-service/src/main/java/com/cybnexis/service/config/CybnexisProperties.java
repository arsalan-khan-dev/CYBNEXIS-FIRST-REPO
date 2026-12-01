package com.cybnexis.service.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.AssertTrue;
import com.cybnexis.service.api.v1.event.TelemetryProvenance;
import com.cybnexis.service.event.EventIngestionProtocol;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Validated
@ConfigurationProperties(prefix = "cybnexis")
public class CybnexisProperties {

    @Valid
    private Deployment deployment = new Deployment();
    @Valid
    private Events events = new Events();
    @Valid
    private Telemetry telemetry = new Telemetry();

    public Deployment getDeployment() {
        return deployment;
    }

    public void setDeployment(Deployment deployment) {
        this.deployment = deployment;
    }

    public Events getEvents() {
        return events;
    }

    public void setEvents(Events events) {
        this.events = events;
    }

    public Telemetry getTelemetry() {
        return telemetry;
    }

    public void setTelemetry(Telemetry telemetry) {
        this.telemetry = telemetry;
    }

    @AssertTrue(message = "Collector provenance policies must be unique, deployment-bound, "
            + "and must not claim unauthenticated REAL sources.")
    public boolean isCollectorProvenancePoliciesValid() {
        if (telemetry == null || telemetry.getProvenance() == null
                || telemetry.getProvenance().getPolicies() == null
                || deployment == null || deployment.getId() == null) {
            return false;
        }
        Set<String> policyKeys = new HashSet<>();
        for (CollectorProvenancePolicy policy
                : telemetry.getProvenance().getPolicies()) {
            if (policy == null || policy.getCollectorId() == null
                    || policy.getDeploymentId() == null
                    || policy.getProtocol() == null
                    || policy.getProvenance() == null
                    || !deployment.getId().equals(policy.getDeploymentId())
                    || policy.getProtocol() == EventIngestionProtocol.EVENT_API) {
                return false;
            }
            String key = policy.getCollectorId() + "\u0000" + policy.getProtocol();
            if (!policyKeys.add(key)) return false;
            if (policy.getProvenance() == TelemetryProvenance.REAL) {
                return false;
            }
        }
        return true;
    }

    public static class Deployment {
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9._-]{1,64}")
        private String id = "local-dev";

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }
    }

    public static class Events {
        @Min(1) @Max(100)
        private int batchLimit = 100;
        @Min(1) @Max(10000)
        private int queueCapacity = 1000;
        @Min(1) @Max(32)
        private int workerCount = 4;
        @Min(1) @Max(100)
        private int maxAttempts = 5;
        @Min(5) @Max(3600)
        private int leaseSeconds = 60;
        @Min(1024) @Max(65536)
        private int maxPayloadBytes = 16384;

        public int getBatchLimit() { return batchLimit; }
        public void setBatchLimit(int batchLimit) { this.batchLimit = batchLimit; }
        public int getQueueCapacity() { return queueCapacity; }
        public void setQueueCapacity(int queueCapacity) { this.queueCapacity = queueCapacity; }
        public int getWorkerCount() { return workerCount; }
        public void setWorkerCount(int workerCount) { this.workerCount = workerCount; }
        public int getMaxAttempts() { return maxAttempts; }
        public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
        public int getLeaseSeconds() { return leaseSeconds; }
        public void setLeaseSeconds(int leaseSeconds) { this.leaseSeconds = leaseSeconds; }
        public int getMaxPayloadBytes() { return maxPayloadBytes; }
        public void setMaxPayloadBytes(int maxPayloadBytes) { this.maxPayloadBytes = maxPayloadBytes; }
    }

    public static class Telemetry {
        @Valid
        private Provenance provenance = new Provenance();

        public Provenance getProvenance() { return provenance; }
        public void setProvenance(Provenance provenance) {
            this.provenance = provenance;
        }
    }

    public static class Provenance {
        @Valid
        private List<CollectorProvenancePolicy> policies = new ArrayList<>();

        public List<CollectorProvenancePolicy> getPolicies() { return policies; }
        public void setPolicies(List<CollectorProvenancePolicy> policies) {
            this.policies = policies == null ? new ArrayList<>() : policies;
        }
    }

    public static class CollectorProvenancePolicy {
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9._-]{1,128}")
        private String collectorId;
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9._-]{1,64}")
        private String deploymentId;
        private EventIngestionProtocol protocol;
        private TelemetryProvenance provenance;
        private List<@NotBlank String> exporterIdentities = new ArrayList<>();
        private List<@NotBlank String> exporterAddresses = new ArrayList<>();

        public String getCollectorId() { return collectorId; }
        public void setCollectorId(String collectorId) { this.collectorId = collectorId; }
        public String getDeploymentId() { return deploymentId; }
        public void setDeploymentId(String deploymentId) {
            this.deploymentId = deploymentId;
        }
        public EventIngestionProtocol getProtocol() { return protocol; }
        public void setProtocol(EventIngestionProtocol protocol) {
            this.protocol = protocol;
        }
        public TelemetryProvenance getProvenance() { return provenance; }
        public void setProvenance(TelemetryProvenance provenance) {
            this.provenance = provenance;
        }
        public List<String> getExporterIdentities() { return exporterIdentities; }
        public void setExporterIdentities(List<String> exporterIdentities) {
            this.exporterIdentities = exporterIdentities == null
                    ? new ArrayList<>() : exporterIdentities;
        }
        public List<String> getExporterAddresses() { return exporterAddresses; }
        public void setExporterAddresses(List<String> exporterAddresses) {
            this.exporterAddresses = exporterAddresses == null
                    ? new ArrayList<>() : exporterAddresses;
        }
    }
}
