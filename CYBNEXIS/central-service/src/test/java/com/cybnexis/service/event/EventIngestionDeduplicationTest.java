package com.cybnexis.service.event;

import com.cybnexis.service.api.v1.event.EventRequest;
import com.cybnexis.service.api.v1.event.TelemetryProvenance;
import com.cybnexis.service.config.CybnexisProperties;
import com.cybnexis.service.config.CybnexisProperties.CollectorProvenancePolicy;
import com.cybnexis.service.organization.OrganizationContext;
import com.cybnexis.service.organization.OrganizationContextProvider;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.springframework.dao.DuplicateKeyException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class EventIngestionDeduplicationTest {
    @Test
    void scopesSameCallerKeyByProtocolIdentity() {
        EventRepository repository = mock(EventRepository.class);
        when(repository.findByDeduplicationKey(
                anyString(), anyString(), any(), anyString(), any(),
                org.mockito.ArgumentMatchers.nullable(String.class)))
                .thenReturn(Optional.empty());
        EventIngestionService service = service(repository);

        service.accept(List.of(flow("IPFIX_FLOW", "shared-key")), "collector-test",
                EventIngestionProtocol.IPFIX);
        service.accept(List.of(flow("NETFLOW_V9_FLOW", "shared-key")), "collector-test",
                EventIngestionProtocol.NETFLOW_V9);
        service.accept(List.of(flow("IPFIX_FLOW", "shared-key")), null,
                EventIngestionProtocol.EVENT_API);

        var keys = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(repository, times(6))
                .findByDeduplicationKey(
                        eq("deployment-test"), keys.capture(), any(), anyString(), any(),
                        org.mockito.ArgumentMatchers.nullable(String.class));
        assertNotEquals(keys.getAllValues().get(0), keys.getAllValues().get(2));
        assertNotEquals(keys.getAllValues().get(0), keys.getAllValues().get(4));
        assertNotEquals(keys.getAllValues().get(2), keys.getAllValues().get(4));
    }

    @Test
    void replaysSameProtocolAndKeyAsDuplicate() {
        EventRepository repository = mock(EventRepository.class);
        when(repository.findByDeduplicationKey(
                anyString(), anyString(), any(), anyString(), any(),
                org.mockito.ArgumentMatchers.nullable(String.class)))
                .thenReturn(
                        Optional.empty(), Optional.empty(), Optional.of(existingEvent()));
        EventIngestionService service = service(repository);

        EventBatchResult result = service.accept(List.of(
                flow("NETFLOW_V9_FLOW", "replay-key"),
                flow("NETFLOW_V9_FLOW", "replay-key")), "collector-test",
                EventIngestionProtocol.NETFLOW_V9);

        assertEquals(1, result.acceptedCount());
        assertEquals(1, result.duplicateCount());
        assertEquals("DUPLICATE", result.accepted().get(1).outcome());
    }

    @Test
    void recognizesExistingLegacyDeduplicationKeyWithinTheSameProtocol() {
        EventRepository repository = mock(EventRepository.class);
        when(repository.findByDeduplicationKey(
                anyString(), anyString(), any(), anyString(), any(),
                org.mockito.ArgumentMatchers.nullable(String.class)))
                .thenReturn(Optional.empty(), Optional.of(existingEvent()));
        EventIngestionService service = service(repository);

        EventBatchResult result = service.accept(
                List.of(flow("NETFLOW_V9_FLOW", "legacy-key")), "collector-test",
                EventIngestionProtocol.NETFLOW_V9);

        assertEquals(1, result.duplicateCount());
        verify(repository, times(2)).findByDeduplicationKey(
                anyString(), anyString(), any(), anyString(), any(),
                org.mockito.ArgumentMatchers.nullable(String.class));
        verifyNoMoreInteractions(repository);
    }

    @Test
    void keepsDifferentKeysDistinctWithinOneProtocol() {
        EventRepository repository = mock(EventRepository.class);
        when(repository.findByDeduplicationKey(
                anyString(), anyString(), any(), anyString(), any(),
                org.mockito.ArgumentMatchers.nullable(String.class)))
                .thenReturn(Optional.empty());
        EventIngestionService service = service(repository);

        service.accept(List.of(
                flow("IPFIX_FLOW", "key-one"),
                flow("IPFIX_FLOW", "key-two")), "collector-test",
                EventIngestionProtocol.IPFIX);

        var keys = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(repository, times(4))
                .findByDeduplicationKey(
                        eq("deployment-test"), keys.capture(), any(), anyString(), any(),
                        org.mockito.ArgumentMatchers.nullable(String.class));
        assertNotEquals(keys.getAllValues().get(0), keys.getAllValues().get(2));
    }

    @Test
    void rejectsMissingOrMalformedProtocolIdentity() {
        EventRepository repository = mock(EventRepository.class);
        EventIngestionService service = service(repository);

        EventBatchResult result = service.accept(List.of(
                flow(null, "missing-type"),
                flow("  ", "blank-type"),
                flowWithSource(null, "IPFIX_FLOW", "null-source")), null);

        assertEquals(3, result.rejectedCount());
        verifyNoInteractions(repository);
    }

    @Test
    void scopesCollectorDeduplicationToAuthenticatedCollectorIdentity() {
        EventRepository repository = mock(EventRepository.class);
        when(repository.findByDeduplicationKey(
                anyString(), anyString(), any(), anyString(), any(),
                org.mockito.ArgumentMatchers.nullable(String.class)))
                .thenReturn(Optional.empty());
        EventIngestionService service = service(repository);

        service.accept(List.of(flow("IPFIX_FLOW", "shared-key", "collector-test")),
                "collector-test", EventIngestionProtocol.IPFIX);
        service.accept(List.of(flow("IPFIX_FLOW", "shared-key", "collector-two")),
                "collector-two", EventIngestionProtocol.IPFIX);

        var keys = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(repository, times(4)).findByDeduplicationKey(
                eq("deployment-test"), keys.capture(), any(), anyString(), any(),
                org.mockito.ArgumentMatchers.nullable(String.class));
        assertNotEquals(keys.getAllValues().get(0), keys.getAllValues().get(2));
        verify(repository, times(2)).findByDeduplicationKey(
                anyString(), anyString(), any(), anyString(),
                eq(EventIngestionProtocol.IPFIX), eq("collector-test"));
        verify(repository, times(2)).findByDeduplicationKey(
                anyString(), anyString(), any(), anyString(),
                eq(EventIngestionProtocol.IPFIX), eq("collector-two"));
    }

    @Test
    void rejectsProvenanceElevationBeforeDeduplicationOrPersistence() {
        EventRepository repository = mock(EventRepository.class);
        EventIngestionService service = service(repository);
        EventRequest elevated = withProvenance(
                flow("IPFIX_FLOW", "elevation-key"), TelemetryProvenance.REAL);

        EventBatchResult result = service.accept(
                List.of(elevated), "collector-test", EventIngestionProtocol.IPFIX);

        assertEquals(1, result.rejectedCount());
        assertTrue(result.accepted().isEmpty());
        verifyNoInteractions(repository);
    }

    @Test
    void concurrentSameProtocolReplayIsResolvedByUniqueKeyRecovery()
            throws Exception {
        CountDownLatch initialLookups = new CountDownLatch(2);
        AtomicInteger lookupCount = new AtomicInteger();
        AtomicInteger insertCount = new AtomicInteger();
        EventRepository repository = mock(EventRepository.class, invocation -> {
            if (invocation.getMethod().getName().equals("findByDeduplicationKey")
                    && invocation.getArguments().length == 6) {
                int lookup = lookupCount.incrementAndGet();
                if (lookup <= 2) {
                    initialLookups.countDown();
                    if (!initialLookups.await(5, TimeUnit.SECONDS)) {
                        throw new AssertionError("Concurrent duplicate lookup timed out.");
                    }
                    return Optional.empty();
                }
                if (lookup <= 4) return Optional.empty();
                return Optional.of(existingEvent());
            }
            if (invocation.getMethod().getName().equals("insert")) {
                if (insertCount.incrementAndGet() == 1) return 101L;
                throw new DuplicateKeyException("simulated unique-key race");
            }
            return Answers.RETURNS_DEFAULTS.answer(invocation);
        });
        EventIngestionService service = service(repository);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> service.accept(
                    List.of(flow("NETFLOW_V9_FLOW", "race-key")), "collector-test",
                    EventIngestionProtocol.NETFLOW_V9));
            var second = executor.submit(() -> service.accept(
                    List.of(flow("NETFLOW_V9_FLOW", "race-key")), "collector-test",
                    EventIngestionProtocol.NETFLOW_V9));

            EventBatchResult firstResult = first.get(10, TimeUnit.SECONDS);
            EventBatchResult secondResult = second.get(10, TimeUnit.SECONDS);

            assertEquals(1, firstResult.acceptedCount() + secondResult.acceptedCount());
            assertEquals(1, firstResult.duplicateCount() + secondResult.duplicateCount());
            assertEquals(2, insertCount.get());
        } finally {
            executor.shutdownNow();
        }
    }

    private EventIngestionService service(EventRepository repository) {
        OrganizationContextProvider context = mock(OrganizationContextProvider.class);
        when(context.requireCurrent()).thenReturn(
                new OrganizationContext("deployment-test", "correlation"));
        CybnexisProperties properties = new CybnexisProperties();
        properties.getDeployment().setId("deployment-test");
        properties.getTelemetry().getProvenance().setPolicies(List.of(
                policy(EventIngestionProtocol.IPFIX),
                policy(EventIngestionProtocol.NETFLOW_V9),
                policy(EventIngestionProtocol.SYSLOG),
                policy("collector-two", EventIngestionProtocol.IPFIX)));
        return new EventIngestionService(
                repository, context, properties,
                mock(EventProcessingDispatcher.class));
    }

    private CollectorProvenancePolicy policy(EventIngestionProtocol protocol) {
        return policy("collector-test", protocol);
    }

    private CollectorProvenancePolicy policy(
            String collectorId, EventIngestionProtocol protocol) {
        CollectorProvenancePolicy policy = new CollectorProvenancePolicy();
        policy.setCollectorId(collectorId);
        policy.setDeploymentId("deployment-test");
        policy.setProtocol(protocol);
        policy.setProvenance(TelemetryProvenance.SIMULATION);
        return policy;
    }

    private EventRequest flow(String eventType, String deduplicationKey) {
        return flow(eventType, deduplicationKey, "collector-test");
    }

    private EventRequest flow(
            String eventType, String deduplicationKey, String collectorId) {
        return new EventRequest(
                "event-id", "1", EventSourceKind.NETWORK_FLOW, eventType,
                "192.0.2.1", "198.51.100.1", 1234, 443, "TCP",
                1L, 64L, Instant.parse("2026-01-01T00:00:00Z"),
                "exporter", null, null, null, null, null, null,
                deduplicationKey, null, null, TelemetryProvenance.SIMULATION,
                collectorId, "192.0.2.1", 42L, 7L,
                Instant.parse("2026-01-01T00:00:01Z"), "{}");
    }

    private EventRequest flowWithSource(
            EventSourceKind sourceKind, String eventType, String deduplicationKey) {
        return new EventRequest(
                "event-id", "1", sourceKind, eventType,
                "192.0.2.1", "198.51.100.1", 1234, 443, "TCP",
                1L, 64L, Instant.parse("2026-01-01T00:00:00Z"),
                "exporter", null, null, null, null, null, null,
                deduplicationKey, null, null, TelemetryProvenance.SIMULATION,
                "collector-test", "192.0.2.1", 42L, 7L,
                Instant.parse("2026-01-01T00:00:01Z"), "{}");
    }

    private EventRequest withProvenance(
            EventRequest event, TelemetryProvenance provenance) {
        return new EventRequest(
                event.eventId(), event.schemaVersion(), event.sourceKind(),
                event.eventType(), event.sourceAddress(), event.destinationAddress(),
                event.sourcePort(), event.destinationPort(), event.protocol(),
                event.packetCount(), event.byteCount(), event.occurredAt(),
                event.exporterIdentity(), event.interfaceMetadata(),
                event.samplingMetadata(), event.syslogFacility(),
                event.syslogSeverity(), event.message(),
                event.structuredAttributes(), event.deduplicationKey(),
                event.originalEventId(), event.correlationId(), provenance,
                event.collectorId(), event.exporterIp(),
                event.observationDomainId(), event.exporterSequence(),
                event.ingestionTimestamp(), event.collectionMetadata());
    }

    private CentralEvent existingEvent() {
        return new CentralEvent(
                101L, "deployment-test", "existing-event",
                EventSourceKind.NETWORK_FLOW, "NETFLOW_V9_FLOW",
                "192.0.2.1", "198.51.100.1", 1234, 443, "TCP",
                1L, 64L, Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-01-01T00:00:01Z"),
                Instant.parse("2026-01-01T00:00:01Z"),
                "QUEUED", true, null, "SIMULATION", "collector-test",
                "192.0.2.1", 42L, 7L,
                Instant.parse("2026-01-01T00:00:01Z"), "{}",
                null, null);
    }
}
