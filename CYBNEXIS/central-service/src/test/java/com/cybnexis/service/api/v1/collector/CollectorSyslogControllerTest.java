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

class CollectorSyslogControllerTest {
    @Test
    void rejectsExpiredMisboundCollectorAndWrongDeployment() throws Exception {
        assertRejectedAuthentication("other-collector", "syslog-test",
                "deployment-test", false);
        assertRejectedAuthentication("syslog-test", "syslog-test",
                "other-deployment", false);
        assertRejectedAuthentication("syslog-test", "syslog-test",
                "deployment-test", true);
    }

    @Test
    void rejectsMissingMutualTlsCertificate() {
        CollectorSyslogController controller = controller(
                mock(EventIngestionService.class),
                mock(OrganizationContextProvider.class));
        MockHttpServletRequest request = request();

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch(syslogEvent()), request));

        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatusCode());
    }

    @Test
    void acceptsOnlyAllowlistedCollectorCertificateAndSyslogEventIdentity()
            throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent())
                .thenReturn(new OrganizationContext("deployment-test", "correlation"));
        when(ingestion.accept(
                anyList(), eq("syslog-test"), eq(EventIngestionProtocol.SYSLOG)))
                .thenReturn(new EventBatchResult(
                        List.of(), List.of(), 1, 0, 0, false));
        CollectorSyslogController controller = controller(ingestion, context);

        MockHttpServletRequest request = request();
        request.setAttribute("jakarta.servlet.request.X509Certificate",
                new X509Certificate[] {certificate()});
        request.addHeader("X-CYBNEXIS-Collector-ID", "syslog-test");
        request.addHeader("X-CYBNEXIS-Deployment-ID", "deployment-test");

        CollectorSyslogController.CollectorBatchRequest batch =
                batch(syslogEvent());
        EventBatchResult result = controller.batch(batch, request);

        assertEquals("syslog:batch", result.batchId());
        assertEquals(batch.checksum(), result.checksum());
        verify(ingestion).accept(
                anyList(), eq("syslog-test"), eq(EventIngestionProtocol.SYSLOG));
    }

    @Test
    void rejectsTamperedBatchBeforeCallingIngestion() throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent())
                .thenReturn(new OrganizationContext("deployment-test", "correlation"));
        CollectorSyslogController controller = controller(ingestion, context);

        MockHttpServletRequest request = authenticatedRequest();
        EventRequest original = syslogEvent();
        String originalChecksum =
                CollectorBatchChecksum.checksum(List.of(original));
        EventRequest modified = syslogEventWith("event-modified", "changed");
        var batch = new CollectorSyslogController.CollectorBatchRequest(
                List.of(modified), "syslog:batch", "syslog-test", originalChecksum);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch, request));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    @Test
    void rejectsMultiEventBatchWithOneTamperedEventAtomically() throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent())
                .thenReturn(new OrganizationContext("deployment-test", "correlation"));
        CollectorSyslogController controller = controller(ingestion, context);

        MockHttpServletRequest request = authenticatedRequest();
        List<EventRequest> original = List.of(
                syslogEventWith("first", "one"),
                syslogEventWith("second", "two"));
        String checksum = CollectorBatchChecksum.checksum(original);
        List<EventRequest> modified = List.of(
                original.get(0), syslogEventWith("second", "tampered"));
        var batch = new CollectorSyslogController.CollectorBatchRequest(
                modified, "syslog:batch", "syslog-test", checksum);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch, request));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    @Test
    void rejectsMissingAndMalformedChecksumsBeforeCallingIngestion() throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent())
                .thenReturn(new OrganizationContext("deployment-test", "correlation"));
        CollectorSyslogController controller = controller(ingestion, context);
        MockHttpServletRequest request = authenticatedRequest();
        EventRequest event = syslogEvent();

        ResponseStatusException missing = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(new CollectorSyslogController.CollectorBatchRequest(
                        List.of(event), "syslog:batch", "syslog-test", null), request));
        ResponseStatusException malformed = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(new CollectorSyslogController.CollectorBatchRequest(
                        List.of(event), "syslog:batch", "syslog-test", "bad"), request));

        assertEquals(HttpStatus.BAD_REQUEST, missing.getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, malformed.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    @Test
    void rejectsNonSyslogEventOnSyslogRoute() throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent())
                .thenReturn(new OrganizationContext("deployment-test", "correlation"));
        CollectorSyslogController controller = controller(ingestion, context);

        MockHttpServletRequest request = request();
        request.setAttribute("jakarta.servlet.request.X509Certificate",
                new X509Certificate[] {certificate()});
        request.addHeader("X-CYBNEXIS-Collector-ID", "syslog-test");
        request.addHeader("X-CYBNEXIS-Deployment-ID", "deployment-test");
        EventRequest flowEvent = new EventRequest(
                "event-id", "1", EventSourceKind.NETWORK_FLOW, "IPFIX_FLOW",
                null, null, null, null, "UDP", null, null, Instant.now(),
                null, null, null, null, null, null, null, null, null, null,
                TelemetryProvenance.REAL, "syslog-test", null,
                null, null, Instant.now(), null);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch(flowEvent), request));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    private CollectorSyslogController controller(
            EventIngestionService ingestion,
            OrganizationContextProvider context) {
        return new CollectorSyslogController(
                ingestion, context, "syslog-test", "deployment-test");
    }

    private MockHttpServletRequest request() {
        return new MockHttpServletRequest();
    }

    private CollectorSyslogController.CollectorBatchRequest batch(EventRequest event) {
        return new CollectorSyslogController.CollectorBatchRequest(
                List.of(event), "syslog:batch", "syslog-test",
                CollectorBatchChecksum.checksum(List.of(event)));
    }

    private EventRequest syslogEvent() {
        return new EventRequest(
                "event-id", "1", EventSourceKind.SYSLOG, "SYSLOG_RFC5424",
                "127.0.0.1", null, null, null, "UDP", null, null, Instant.now(),
                "host", null, null, "20", "5", "", "{}", "syslog-event",
                null, null, TelemetryProvenance.SIMULATION, "syslog-test",
                "127.0.0.1", null, null, Instant.now(), "{}");
    }

    private EventRequest syslogEventWith(String eventId, String message) {
        return new EventRequest(
                eventId, "1", EventSourceKind.SYSLOG, "SYSLOG_RFC5424",
                "127.0.0.1", null, null, null, "UDP", null, null, Instant.now(),
                "host", null, null, "20", "5", message, "{}", eventId,
                null, null, TelemetryProvenance.SIMULATION, "syslog-test",
                "127.0.0.1", null, null, Instant.now(), "{}");
    }

    private MockHttpServletRequest authenticatedRequest() throws Exception {
        return authenticatedRequest("syslog-test", "syslog-test",
                "deployment-test", false);
    }

    private void assertRejectedAuthentication(
            String certificateId, String headerId, String deploymentId,
            boolean expired) throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent())
                .thenReturn(new OrganizationContext("deployment-test", "correlation"));
        CollectorSyslogController controller = controller(ingestion, context);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch(syslogEvent()),
                        authenticatedRequest(certificateId, headerId, deploymentId, expired)));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    private MockHttpServletRequest authenticatedRequest(
            String certificateId, String headerId, String deploymentId,
            boolean expired) throws Exception {
        MockHttpServletRequest request = request();
        request.setAttribute("jakarta.servlet.request.X509Certificate",
                new X509Certificate[] {certificate(certificateId, expired)});
        request.addHeader("X-CYBNEXIS-Collector-ID", headerId);
        request.addHeader("X-CYBNEXIS-Deployment-ID", deploymentId);
        return request;
    }

    private X509Certificate certificate() throws Exception {
        return certificate("syslog-test", false);
    }

    private X509Certificate certificate(String collectorId, boolean expired)
            throws Exception {
        X509Certificate certificate = mock(X509Certificate.class);
        when(certificate.getSubjectX500Principal())
                .thenReturn(new X500Principal("CN=" + collectorId));
        if (expired) {
            doThrow(new CertificateExpiredException())
                    .when(certificate).checkValidity();
        } else {
            doNothing().when(certificate).checkValidity();
        }
        return certificate;
    }
}
