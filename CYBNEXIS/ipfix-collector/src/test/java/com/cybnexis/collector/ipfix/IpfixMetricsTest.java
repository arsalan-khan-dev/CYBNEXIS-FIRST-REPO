package com.cybnexis.collector.ipfix;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class IpfixMetricsTest {

    @Test
    void healthSnapshotIncludesBoundedOperationalCounters() {
        IpfixMetrics metrics = new IpfixMetrics();
        metrics.datagramsReceived.incrementAndGet();
        metrics.acceptedPackets.incrementAndGet();
        metrics.rejectedPackets.incrementAndGet();
        metrics.malformedMessages.incrementAndGet();
        metrics.unknownTemplates.incrementAndGet();
        metrics.sequenceGaps.incrementAndGet();
        metrics.queueDrops.incrementAndGet();
        metrics.deliveryFailures.incrementAndGet();
        metrics.successfulDeliveries.incrementAndGet();
        metrics.recordSpoolAdmissionFailure(
                EncryptedSpool.AdmissionFailure.CAPACITY);
        metrics.recordSpoolAdmissionFailure(
                EncryptedSpool.AdmissionFailure.LOCK);
        metrics.recordSpoolAdmissionFailure(
                EncryptedSpool.AdmissionFailure.ENCRYPTION);
        metrics.recordSpoolAdmissionFailure(
                EncryptedSpool.AdmissionFailure.TEMPORARY_WRITE);
        metrics.recordSpoolAdmissionFailure(
                EncryptedSpool.AdmissionFailure.DISK_IO);
        metrics.recordSpoolAdmissionFailure(
                EncryptedSpool.AdmissionFailure.PERSISTENCE);

        String json = metrics.snapshotJson(4096, 2, 3, true);
        assertTrue(json.contains("\"processRunning\":true"));
        assertTrue(json.contains("\"centralDeliveryReadiness\":\"NOT_PROBED\","
                + "\"datagramsReceived\":1"));
        assertTrue(json.contains("\"datagramsReceived\":1"));
        assertTrue(json.contains("\"acceptedPackets\":1"));
        assertTrue(json.contains("\"rejectedPackets\":1"));
        assertTrue(json.contains("\"malformedPackets\":1"));
        assertTrue(json.contains("\"templateMisses\":1"));
        assertTrue(json.contains("\"sequenceGaps\":1"));
        assertTrue(json.contains("\"queueSaturation\":1"));
        assertTrue(json.contains("\"rateLimitedPackets\":0"));
        assertTrue(json.contains("\"queuedPackets\":3"));
        assertTrue(json.contains("\"spoolBacklogBytes\":4096"));
        assertTrue(json.contains("\"corruptSpoolRecords\":2"));
        assertTrue(json.contains("\"deliveryFailures\":1"));
        assertTrue(json.contains("\"successfulDeliveries\":1"));
        assertTrue(json.contains("\"spoolCapacityRejections\":1"));
        assertTrue(json.contains("\"spoolLockFailures\":1"));
        assertTrue(json.contains("\"spoolEncryptionFailures\":1"));
        assertTrue(json.contains("\"spoolTemporaryWriteFailures\":1"));
        assertTrue(json.contains("\"spoolDiskIoFailures\":1"));
        assertTrue(json.contains("\"spoolPersistenceFailures\":1"));
        assertTrue(json.contains("\"deliveryAttempts\":0"));
        assertTrue(json.contains("\"retryAttempts\":0"));
        assertTrue(json.contains("\"retryableDeliveryFailures\":0"));
        assertTrue(json.contains("\"permanentDeliveryFailures\":0"));
        assertTrue(json.contains("\"successfulReplayDeliveries\":0"));
        assertTrue(json.contains("\"failedReplayDeliveries\":0"));
        assertTrue(json.contains("\"pendingRetryRecords\":0"));
        assertTrue(json.contains("\"spoolStorageBytes\":0"));

        metrics.recordDeliveryAttempt(
                CentralIngestionClient.DeliveryStatus.RETRYABLE_FAILURE);
        metrics.recordReplay(new EncryptedSpool.ReplayResult(
                2, 1, 1, 1, 0, 1));
        metrics.setPendingRetry(1, 4096);
        String replayJson = metrics.snapshotJson(4096, 0, 3, true);
        assertTrue(replayJson.contains("\"deliveryAttempts\":1"));
        assertTrue(replayJson.contains("\"retryAttempts\":2"));
        assertTrue(replayJson.contains("\"retryableDeliveryFailures\":2"));
        assertTrue(replayJson.contains("\"successfulReplayDeliveries\":1"));
        assertTrue(replayJson.contains("\"failedReplayDeliveries\":1"));
        assertTrue(replayJson.contains("\"pendingRetryRecords\":1"));
        assertTrue(replayJson.contains("\"spoolStorageBytes\":4096"));
    }
}
