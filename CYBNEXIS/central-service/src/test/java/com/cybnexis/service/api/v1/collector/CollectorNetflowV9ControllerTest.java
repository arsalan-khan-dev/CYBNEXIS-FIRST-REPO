package com.cybnexis.service.api.v1.collector;

import com.cybnexis.service.api.v1.event.EventRequest;
import com.cybnexis.service.api.v1.event.TelemetryProvenance;
import com.cybnexis.service.event.EventBatchResult;
import com.cybnexis.service.event.EventIngestionProtocol;
import com.cybnexis.service.event.EventIngestionService;
import com.cybnexis.service.event.EventSourceKind;
import com.cybnexis.service.organization.OrganizationContext;
import com.cybnexis.service.organization.OrganizationContextProvider;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import javax.security.auth.x500.X500Principal;
import java.security.cert.X509Certificate;
import java.security.cert.CertificateExpiredException;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class CollectorNetflowV9ControllerTest {
    @Test
    void rejectsExpiredMisboundCollectorAndWrongDeployment() throws Exception {
        assertRejectedAuthentication("other-collector", "netflow-test",
                "deployment-test", false);
        assertRejectedAuthentication("netflow-test", "netflow-test",
                "other-deployment", false);
        assertRejectedAuthentication("netflow-test", "netflow-test",
                "deployment-test", true);
    }

    @Test
    void acceptsOnlyExactNetflowV9FlowIdentity() throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        OrganizationContextProvider context = context();
        when(ingestion.accept(
                anyList(), eq("netflow-test"), eq(EventIngestionProtocol.NETFLOW_V9)))
                .thenReturn(new EventBatchResult(
                        List.of(), List.of(), 1, 0, 0, false));
        CollectorNetflowV9Controller controller = controller(ingestion, context);

        EventRequest valid = event(
                EventSourceKind.NETWORK_FLOW, "NETFLOW_V9_FLOW");
        var result = controller.batch(batch(valid), authenticatedRequest());

        assertEquals(1, result.acceptedCount());
        verify(ingestion).accept(
                anyList(), eq("netflow-test"), eq(EventIngestionProtocol.NETFLOW_V9));
    }

    @Test
    void rejectsUnknownPrefixedForeignAndMissingEventTypes() throws Exception {
        for (EventRequest event : List.of(
                event(EventSourceKind.NETWORK_FLOW, "NETFLOW_V9_OPTIONS"),
                event(EventSourceKind.NETWORK_FLOW, "IPFIX_FLOW"),
                event(EventSourceKind.SYSLOG, "SYSLOG_RFC5424"))) {
            assertRejected(event);
        }
        assertRejected(event(EventSourceKind.NETWORK_FLOW, null));
    }

    @Test
    void rejectsNetflowBatchWhosePayloadDoesNotMatchItsChecksum() throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        CollectorNetflowV9Controller controller =
                controller(ingestion, context());
        EventRequest original = event(
                EventSourceKind.NETWORK_FLOW, "NETFLOW_V9_FLOW");
        String checksum = CollectorBatchChecksum.checksum(List.of(original));
        EventRequest changed = new EventRequest(
                original.eventId(), original.schemaVersion(), original.sourceKind(),
                original.eventType(), original.sourceAddress(),
                original.destinationAddress(), original.sourcePort(),
                original.destinationPort(), original.protocol(), original.packetCount(),
                original.byteCount(), original.occurredAt(), original.exporterIdentity(),
                original.interfaceMetadata(), original.samplingMetadata(),
                original.syslogFacility(), original.syslogSeverity(), "tampered",
                original.structuredAttributes(), original.deduplicationKey(),
                original.originalEventId(), original.correlationId(),
                original.provenance(), original.collectorId(), original.exporterIp(),
                original.observationDomainId(), original.exporterSequence(),
                original.ingestionTimestamp(), original.collectionMetadata());
        var batch = new CollectorNetflowV9Controller.CollectorBatchRequest(
                List.of(changed), "netflow-v9:batch", "netflow-test", checksum);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch, authenticatedRequest()));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    @Test
    void rejectsWholeBatchWhenOneEventHasForeignProtocolIdentity() throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        CollectorNetflowV9Controller controller =
                controller(ingestion, context());
        List<EventRequest> events = List.of(
                event(EventSourceKind.NETWORK_FLOW, "NETFLOW_V9_FLOW"),
                event(EventSourceKind.NETWORK_FLOW, "IPFIX_FLOW"));
        var batch = new CollectorNetflowV9Controller.CollectorBatchRequest(
                events, "netflow-v9:batch", "netflow-test",
                CollectorBatchChecksum.checksum(events));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch, authenticatedRequest()));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    private void assertRejected(EventRequest event) throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        CollectorNetflowV9Controller controller =
                controller(ingestion, context());
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch(event), authenticatedRequest()));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    private CollectorNetflowV9Controller controller(
            EventIngestionService ingestion,
            OrganizationContextProvider context) {
        return new CollectorNetflowV9Controller(
                ingestion, context, "netflow-test", "deployment-test");
    }

    private OrganizationContextProvider context() {
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent())
                .thenReturn(new OrganizationContext("deployment-test", "correlation"));
        return context;
    }

    private CollectorNetflowV9Controller.CollectorBatchRequest batch(
            EventRequest event) {
        return new CollectorNetflowV9Controller.CollectorBatchRequest(
                List.of(event), "netflow-v9:batch", "netflow-test",
                CollectorBatchChecksum.checksum(List.of(event)));
    }

    private EventRequest event(EventSourceKind sourceKind, String eventType) {
        return new EventRequest(
                "event-id", "1", sourceKind, eventType,
                "192.0.2.1", "198.51.100.1", 1234, 443, "TCP",
                1L, 64L, Instant.parse("2026-01-01T00:00:00Z"),
                "exporter", null, null, null, null, "message", "{}",
                "same-key", null, null, TelemetryProvenance.SIMULATION,
                "netflow-test", "192.0.2.1", 42L, 7L,
                Instant.parse("2026-01-01T00:00:01Z"), "{}");
    }

    private MockHttpServletRequest authenticatedRequest() throws Exception {
        return authenticatedRequest("netflow-test", "netflow-test",
                "deployment-test", false);
    }

    private void assertRejectedAuthentication(
            String certificateId, String headerId, String deploymentId,
            boolean expired) throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        CollectorNetflowV9Controller controller =
                controller(ingestion, context());
        MockHttpServletRequest request = authenticatedRequest(
                certificateId, headerId, deploymentId, expired);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch(event(
                        EventSourceKind.NETWORK_FLOW, "NETFLOW_V9_FLOW")), request));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    private MockHttpServletRequest authenticatedRequest(
            String certificateId, String headerId, String deploymentId,
            boolean expired) throws Exception {
        X509Certificate certificate = mock(X509Certificate.class);
        when(certificate.getSubjectX500Principal())
                .thenReturn(new X500Principal("CN=" + certificateId));
        if (expired) {
            doThrow(new CertificateExpiredException())
                    .when(certificate).checkValidity();
        } else {
            doNothing().when(certificate).checkValidity();
        }
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("jakarta.servlet.request.X509Certificate",
                new X509Certificate[] {certificate});
        request.addHeader("X-CYBNEXIS-Collector-ID", headerId);
        request.addHeader("X-CYBNEXIS-Deployment-ID", deploymentId);
        return request;
    }
}
