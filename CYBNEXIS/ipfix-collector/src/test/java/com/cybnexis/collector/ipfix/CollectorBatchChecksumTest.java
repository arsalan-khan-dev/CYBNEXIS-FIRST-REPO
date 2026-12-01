package com.cybnexis.collector.ipfix;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.HexFormat;

import static org.junit.jupiter.api.Assertions.*;

class CollectorBatchChecksumTest {
    @Test
    void hashesTheCanonicalEventsArrayContract() throws Exception {
        assertEquals(
                expectedChecksum("[{\"eventId\":\"test\"}]"),
                CollectorBatchChecksum.checksum(List.of("{\"eventId\":\"test\"}")));
    }

    @Test
    void canonicalizesObjectKeyOrderWhitespaceAndNullFields() {
        String first = "{\"eventId\":\"one\",\"extra\":null,\"count\":1}";
        String reordered = "{ \"count\" : 1, \"eventId\" : \"one\" }";

        assertEquals(
                CollectorBatchChecksum.checksum(List.of(first)),
                CollectorBatchChecksum.checksum(List.of(reordered)));
    }

    @Test
    void changesWhenAnEventValueOrBatchOrderChanges() {
        String first = "{\"eventId\":\"one\"}";
        String second = "{\"eventId\":\"two\"}";

        assertNotEquals(
                CollectorBatchChecksum.checksum(List.of(first)),
                CollectorBatchChecksum.checksum(List.of("{\"eventId\":\"changed\"}")));
        assertNotEquals(
                CollectorBatchChecksum.checksum(List.of(first, second)),
                CollectorBatchChecksum.checksum(List.of(second, first)));
    }

    @Test
    void rejectsMalformedEventJson() {
        assertThrows(IllegalArgumentException.class,
                () -> CollectorBatchChecksum.checksum(List.of("{")));
    }

    @Test
    void upgradesOnlyVerifiedLegacySpoolChecksums() throws Exception {
        String event = "{\"eventId\":\"legacy\"}";
        String legacy = expectedChecksum(event);
        String envelope = "{\"batchId\":\"old-batch\",\"checksum\":\""
                + legacy + "\",\"events\":[" + event + "]}";

        CollectorBatchChecksum.ReplayEnvelope replay =
                CollectorBatchChecksum.normalizeReplayEnvelope(envelope, legacy);

        String current = CollectorBatchChecksum.checksum(List.of(event));
        assertEquals(current, replay.checksum());
        assertTrue(replay.json().contains("\"checksum\":\"" + current + "\""));
        assertNotEquals(legacy, current);
    }

    @Test
    void doesNotUpgradeLegacyEnvelopeWithMismatchedChecksum() {
        String event = "{\"eventId\":\"modified\"}";
        String stale = "ab".repeat(32);
        String envelope = "{\"batchId\":\"old-batch\",\"checksum\":\""
                + stale + "\",\"events\":[" + event + "]}";

        CollectorBatchChecksum.ReplayEnvelope replay =
                CollectorBatchChecksum.normalizeReplayEnvelope(envelope, stale);

        assertEquals(stale, replay.checksum());
        assertEquals(envelope, replay.json());
    }

    private String expectedChecksum(String canonicalPayload) throws Exception {
        return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(
                        canonicalPayload.getBytes(StandardCharsets.UTF_8)));
    }
}
