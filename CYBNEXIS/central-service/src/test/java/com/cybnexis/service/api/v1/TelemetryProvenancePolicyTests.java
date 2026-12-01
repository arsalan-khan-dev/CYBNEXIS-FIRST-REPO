package com.cybnexis.service.api.v1;

import com.cybnexis.service.api.v1.event.TelemetryProvenance;
import com.cybnexis.service.api.v1.event.TelemetryProvenancePolicy;
import com.cybnexis.service.config.CybnexisProperties.CollectorProvenancePolicy;
import com.cybnexis.service.event.EventIngestionProtocol;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TelemetryProvenancePolicyTests {

    @Test
    void eventApiDefaultsUnknownAndCannotClaimReal() {
        assertEquals(TelemetryProvenance.UNKNOWN,
                resolve(null, null, null, EventIngestionProtocol.EVENT_API,
                        "deployment-1", null, null, List.of()));
        assertEquals(TelemetryProvenance.SIMULATION,
                resolve(TelemetryProvenance.SIMULATION, null, null,
                        EventIngestionProtocol.EVENT_API, "deployment-1",
                        null, null, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> resolve(TelemetryProvenance.REAL, null, null,
                        EventIngestionProtocol.EVENT_API, "deployment-1",
                        null, null, List.of()));
    }

    @Test
    void collectorIdentityAloneDoesNotApproveRealProvenance() {
        assertThrows(IllegalArgumentException.class,
                () -> resolve(TelemetryProvenance.REAL,
                        "collector-1", "collector-1",
                        EventIngestionProtocol.IPFIX, "deployment-1",
                        "192.0.2.10", "192.0.2.10", List.of()));
    }

    @Test
    void simulationPolicyRejectsPayloadElevationAndPreservesSimulation() {
        List<CollectorProvenancePolicy> policies =
                List.of(policy(EventIngestionProtocol.IPFIX,
                        TelemetryProvenance.SIMULATION, List.of(), List.of()));
        assertEquals(TelemetryProvenance.SIMULATION,
                resolve(TelemetryProvenance.SIMULATION,
                        "collector-1", "collector-1",
                        EventIngestionProtocol.IPFIX, "deployment-1",
                        "virtual-exporter", "192.0.2.10", policies));
        assertThrows(IllegalArgumentException.class,
                () -> resolve(TelemetryProvenance.REAL,
                        "collector-1", "collector-1",
                        EventIngestionProtocol.IPFIX, "deployment-1",
                        "virtual-exporter", "192.0.2.10", policies));
    }

    @Test
    void protocolSpecificPoliciesApplyConsistently() {
        for (EventIngestionProtocol protocol : List.of(
                EventIngestionProtocol.IPFIX,
                EventIngestionProtocol.NETFLOW_V9,
                EventIngestionProtocol.SYSLOG)) {
            List<CollectorProvenancePolicy> policies =
                    List.of(policy(protocol, TelemetryProvenance.SIMULATION,
                            List.of(), List.of()));
            assertEquals(TelemetryProvenance.SIMULATION,
                    resolve(TelemetryProvenance.SIMULATION,
                            "collector-1", "collector-1", protocol,
                            "deployment-1", "lab-source", "192.0.2.10",
                            policies));
            assertThrows(IllegalArgumentException.class,
                    () -> resolve(TelemetryProvenance.REAL,
                            "collector-1", "collector-1", protocol,
                            "deployment-1", "lab-source", "192.0.2.10",
                            policies));
        }
    }

    @Test
    void realIsRejectedEvenWhenPayloadClaimsConfiguredExporterScope() {
        List<CollectorProvenancePolicy> policies =
                List.of(policy(EventIngestionProtocol.IPFIX,
                        TelemetryProvenance.REAL,
                        List.of("router-a"), List.of("192.0.2.10")));
        assertThrows(IllegalArgumentException.class,
                () -> resolve(
                        TelemetryProvenance.REAL,
                        "collector-1", "collector-1",
                        EventIngestionProtocol.IPFIX, "deployment-1",
                        "router-a", "192.0.2.10", policies));
    }

    @Test
    void configuredExporterScopeConstrainsSimulationAndUnknownSources() {
        List<CollectorProvenancePolicy> policies =
                List.of(policy(EventIngestionProtocol.IPFIX,
                        TelemetryProvenance.SIMULATION,
                        List.of("lab-exporter"), List.of("192.0.2.10")));
        assertEquals(TelemetryProvenance.SIMULATION,
                resolve(TelemetryProvenance.SIMULATION,
                        "collector-1", "collector-1",
                        EventIngestionProtocol.IPFIX, "deployment-1",
                        "lab-exporter", "192.0.2.10", policies));
        assertThrows(IllegalArgumentException.class,
                () -> resolve(TelemetryProvenance.SIMULATION,
                        "collector-1", "collector-1",
                        EventIngestionProtocol.IPFIX, "deployment-1",
                        "unapproved-exporter", "192.0.2.10", policies));
    }

    @Test
    void unknownPolicyNeverPromotesMissingOrUnknownOrigin() {
        List<CollectorProvenancePolicy> policies =
                List.of(policy(EventIngestionProtocol.SYSLOG,
                        TelemetryProvenance.UNKNOWN, List.of(), List.of()));
        assertEquals(TelemetryProvenance.UNKNOWN,
                resolve(null, "collector-1", "collector-1",
                        EventIngestionProtocol.SYSLOG, "deployment-1",
                        "host-a", "192.0.2.20", policies));
        assertThrows(IllegalArgumentException.class,
                () -> resolve(TelemetryProvenance.REAL,
                        "collector-1", "collector-1",
                        EventIngestionProtocol.SYSLOG, "deployment-1",
                        "host-a", "192.0.2.20", policies));
    }

    private TelemetryProvenance resolve(
            TelemetryProvenance requested,
            String payloadCollectorId,
            String authenticatedCollectorId,
            EventIngestionProtocol protocol,
            String deploymentId,
            String exporterIdentity,
            String exporterAddress,
            List<CollectorProvenancePolicy> policies) {
        return TelemetryProvenancePolicy.resolve(
                requested, payloadCollectorId, authenticatedCollectorId,
                protocol, deploymentId, exporterIdentity, exporterAddress, policies);
    }

    private CollectorProvenancePolicy policy(
            EventIngestionProtocol protocol,
            TelemetryProvenance provenance,
            List<String> exporterIdentities,
            List<String> exporterAddresses) {
        CollectorProvenancePolicy policy = new CollectorProvenancePolicy();
        policy.setCollectorId("collector-1");
        policy.setDeploymentId("deployment-1");
        policy.setProtocol(protocol);
        policy.setProvenance(provenance);
        policy.setExporterIdentities(exporterIdentities);
        policy.setExporterAddresses(exporterAddresses);
        return policy;
    }
}
