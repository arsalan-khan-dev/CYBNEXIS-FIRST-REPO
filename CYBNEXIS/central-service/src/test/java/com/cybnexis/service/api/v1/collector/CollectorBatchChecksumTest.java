package com.cybnexis.service.api.v1.collector;

import com.cybnexis.service.api.v1.event.EventRequest;
import com.cybnexis.service.api.v1.event.TelemetryProvenance;
import com.cybnexis.service.event.EventSourceKind;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CollectorBatchChecksumTest {
    @Test
    void hashesTheCanonicalEventsArrayContract() throws Exception {
        EventRequest event = new EventRequest(
                "test", null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null,
                null, null);

        assertEquals(expectedChecksum("[{\"eventId\":\"test\"}]"),
                CollectorBatchChecksum.checksum(List.of(event)));
    }

    @Test
    void acceptsValidChecksumAndRejectsMissingMalformedAndIncorrectChecksums() {
        List<EventRequest> events = List.of(event("one", "message"));
        String checksum = CollectorBatchChecksum.checksum(events);

        assertTrue(CollectorBatchChecksum.matches(events, checksum));
        assertFalse(CollectorBatchChecksum.matches(events, null));
        assertFalse(CollectorBatchChecksum.matches(events, "not-a-checksum"));
        assertFalse(CollectorBatchChecksum.matches(events, "0".repeat(64)));
    }

    @Test
    void detectsPayloadMutationAfterChecksumGeneration() {
        List<EventRequest> original = List.of(event("one", "original"));
        String checksum = CollectorBatchChecksum.checksum(original);

        assertFalse(CollectorBatchChecksum.matches(
                List.of(event("one", "modified")), checksum));
    }

    @Test
    void verifiesAllEventsInOrderForMultiEventBatch() {
        List<EventRequest> original = List.of(
                event("one", "first"), event("two", "second"));
        String checksum = CollectorBatchChecksum.checksum(original);

        assertTrue(CollectorBatchChecksum.matches(original, checksum));
        assertFalse(CollectorBatchChecksum.matches(
                List.of(event("one", "first"), event("two", "tampered")),
                checksum));
        assertFalse(CollectorBatchChecksum.matches(
                List.of(original.get(1), original.get(0)), checksum));
    }

    private EventRequest event(String eventId, String message) {
        return new EventRequest(
                eventId, "1", EventSourceKind.SYSLOG, "SYSLOG_RFC5424",
                "127.0.0.1", null, null, null, "UDP", null, null,
                Instant.parse("2026-01-01T00:00:00Z"),
                "host", null, null, "20", "5", message, "{}",
                eventId, null, null, TelemetryProvenance.SIMULATION,
                "syslog-test", "127.0.0.1", null, null,
                Instant.parse("2026-01-01T00:00:01Z"), "{}");
    }

    private String expectedChecksum(String canonicalPayload) throws Exception {
        return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(
                        canonicalPayload.getBytes(StandardCharsets.UTF_8)));
    }
}
