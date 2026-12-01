package com.cybnexis.service.api.v1.collector;

import com.cybnexis.service.api.v1.event.EventRequest;
import com.cybnexis.service.api.v1.event.TelemetryProvenance;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class CollectorIpfixControllerTest {
    @Test
    void rejectsExpiredMisboundCollectorAndWrongDeployment() throws Exception {
        assertRejectedAuthentication("other-collector", "ipfix-test",
                "deployment-test", false);
        assertRejectedAuthentication("ipfix-test", "ipfix-test",
                "other-deployment", false);
        assertRejectedAuthentication("ipfix-test", "ipfix-test",
                "deployment-test", true);
    }

    @Test
    void rejectsIpfixPayloadModifiedAfterChecksumGeneration() throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent())
                .thenReturn(new OrganizationContext("deployment-test", "correlation"));
        CollectorIpfixController controller = new CollectorIpfixController(
                ingestion, context, "ipfix-test", "deployment-test");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("jakarta.servlet.request.X509Certificate",
                new X509Certificate[] {certificate()});
        request.addHeader("X-CYBNEXIS-Collector-ID", "ipfix-test");
        request.addHeader("X-CYBNEXIS-Deployment-ID", "deployment-test");

        EventRequest original = flowEvent("10.0.0.1");
        String checksum = CollectorBatchChecksum.checksum(List.of(original));
        EventRequest modified = flowEvent("10.0.0.2");
        var batch = new CollectorIpfixController.CollectorBatchRequest(
                List.of(modified), "ipfix:batch", "ipfix-test", checksum);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch, request));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    @Test
    void rejectsNonIpfixEventOnIpfixRoute() throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent())
                .thenReturn(new OrganizationContext("deployment-test", "correlation"));
        CollectorIpfixController controller = new CollectorIpfixController(
                ingestion, context, "ipfix-test", "deployment-test");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("jakarta.servlet.request.X509Certificate",
                new X509Certificate[] {certificate()});
        request.addHeader("X-CYBNEXIS-Collector-ID", "ipfix-test");
        request.addHeader("X-CYBNEXIS-Deployment-ID", "deployment-test");

        EventRequest syslog = new EventRequest(
                "event-id", "1", EventSourceKind.SYSLOG, "SYSLOG_RFC5424",
                "127.0.0.1", null, null, null, "UDP", null, null, Instant.now(),
                "host", null, null, "20", "5", "message", "{}", "syslog-event",
                null, null, TelemetryProvenance.REAL, "ipfix-test",
                "127.0.0.1", null, null, Instant.now(), "{}");
        CollectorIpfixController.CollectorBatchRequest batch =
                new CollectorIpfixController.CollectorBatchRequest(
                        List.of(syslog), "ipfix:batch", "ipfix-test", "ab".repeat(32));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch, request));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(ingestion);
    }

    private EventRequest flowEvent(String destinationAddress) {
        return new EventRequest(
                "event-id", "1", EventSourceKind.NETWORK_FLOW, "IPFIX_FLOW",
                "192.0.2.1", destinationAddress, 1234, 443, "TCP",
                1L, 64L, Instant.parse("2026-01-01T00:00:00Z"),
                "exporter", null, null, null, null, null, null,
                "dedup-key", null, null, TelemetryProvenance.SIMULATION,
                "ipfix-test", "192.0.2.1", 42L, 7L,
                Instant.parse("2026-01-01T00:00:01Z"), "{}");
    }

    private X509Certificate certificate() throws Exception {
        return certificate("ipfix-test", false);
    }

    private void assertRejectedAuthentication(
            String certificateId, String headerId, String deploymentId,
            boolean expired) throws Exception {
        EventIngestionService ingestion = mock(EventIngestionService.class);
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent())
                .thenReturn(new OrganizationContext("deployment-test", "correlation"));
        CollectorIpfixController controller = new CollectorIpfixController(
                ingestion, context, "ipfix-test", "deployment-test");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute("jakarta.servlet.request.X509Certificate",
                new X509Certificate[] {certificate(certificateId, expired)});
        request.addHeader("X-CYBNEXIS-Collector-ID", headerId);
        request.addHeader("X-CYBNEXIS-Deployment-ID", deploymentId);
        var batch = new CollectorIpfixController.CollectorBatchRequest(
                List.of(flowEvent("10.0.0.2")), "ipfix:batch", "ipfix-test",
                CollectorBatchChecksum.checksum(List.of(flowEvent("10.0.0.2"))));

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> controller.batch(batch, request));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verifyNoInteractions(ingestion);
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
