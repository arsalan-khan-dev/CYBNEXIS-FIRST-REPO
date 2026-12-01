package com.cybnexis.collector.ipfix;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SequenceTrackerTest {
    @Test
    void detectsGapDuplicateAndOutOfOrder() {
        SequenceTracker tracker = new SequenceTracker();
        ExporterKey key = new ExporterKey("192.0.2.1", 10);
        assertEquals("NORMAL",
                tracker.classify(key, 100, 0, true, new byte[] {1}).status());
        assertEquals("GAP",
                tracker.classify(key, 104, 0, true, new byte[] {2}).status());
        assertEquals("DUPLICATE",
                tracker.classify(key, 104, 0, true, new byte[] {2}).status());
        assertEquals("OUT_OF_ORDER_OR_RESTART",
                tracker.classify(key, 102, 0, true, new byte[] {3}).status());
    }

    @Test
    void allowsTemplateAndDataMessagesToShareSequenceNumber() {
        SequenceTracker tracker = new SequenceTracker();
        ExporterKey key = new ExporterKey("192.0.2.1", 10);
        assertEquals("NORMAL",
                tracker.classify(key, 100, 0, true, new byte[] {1}).status());
        assertEquals("NORMAL",
                tracker.classify(key, 100, 1, true, new byte[] {2}).status());
        assertEquals("DUPLICATE",
                tracker.classify(key, 100, 1, true, new byte[] {2}).status());
        assertEquals("NORMAL",
                tracker.classify(key, 101, 1, true, new byte[] {3}).status());
    }

    @Test
    void handlesSequenceWrapAndUnknownRecordCounts() {
        SequenceTracker tracker = new SequenceTracker();
        ExporterKey key = new ExporterKey("192.0.2.1", 10);
        assertEquals("NORMAL",
                tracker.classify(key, 0xffff_ffffL, 1, true, new byte[] {1}).status());
        assertEquals("NORMAL",
                tracker.classify(key, 0, 0, true, new byte[] {2}).status());
        assertEquals("GAP",
                tracker.classify(key, 7, 0, false, new byte[] {3}).status());
        assertEquals("NORMAL",
                tracker.classify(key, 8, 1, true, new byte[] {4}).status());
    }

    @Test
    void sequenceStateCapacityEvictsOldestExporter() {
        SequenceTracker tracker = new SequenceTracker(
                java.time.Duration.ofHours(24), 2);
        tracker.classify(new ExporterKey("192.0.2.1", 1),
                1, 1, true, new byte[] {1});
        tracker.classify(new ExporterKey("192.0.2.2", 1),
                1, 1, true, new byte[] {2});
        tracker.classify(new ExporterKey("192.0.2.3", 1),
                1, 1, true, new byte[] {3});
        assertEquals(2, tracker.size());
    }

    @Test
    void sequenceStateExpiresStaleExporter() {
        SequenceTracker tracker = new SequenceTracker(
                java.time.Duration.ofMillis(1), 100);
        tracker.classify(new ExporterKey("192.0.2.1", 1),
                1, 1, true, new byte[] {1});
        try {
            Thread.sleep(5);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        assertEquals(0, tracker.size());
    }

    @Test
    void sequenceResetAfterExporterRestartDoesNotSuppressLegitimateRecords() {
        SequenceTracker tracker = new SequenceTracker();
        ExporterKey key = new ExporterKey("192.0.2.1", 10);
        assertEquals("NORMAL",
                tracker.classify(key, 100, 1, true, new byte[] {1}).status());
        assertEquals("OUT_OF_ORDER_OR_RESTART",
                tracker.classify(key, 1, 1, true, new byte[] {2}).status());
        assertEquals("NORMAL",
                tracker.classify(key, 2, 1, true, new byte[] {3}).status());
    }

    @Test
    void replayAfterCollectorRestartIsDetectableByFingerprintAndNewLegitimateRecordIsAccepted() {
        ExporterKey key = new ExporterKey("192.0.2.1", 10);
        SequenceTracker firstProcess = new SequenceTracker();
        assertEquals("NORMAL",
                firstProcess.classify(key, 100, 1, true,
                        new byte[] {1}).status());

        SequenceTracker restartedProcess = new SequenceTracker();
        assertEquals("NORMAL",
                restartedProcess.classify(key, 100, 1, true,
                        new byte[] {1}).status());
        assertEquals("NORMAL",
                restartedProcess.classify(key, 101, 1, true,
                        new byte[] {2}).status());
    }
}
