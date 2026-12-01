package com.cybnexis.collector.ipfix;

import com.cybnexis.collector.testing.TlsTestMaterial;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class EncryptedSpoolTest {

    @Test
    void spoolCiphertextDoesNotContainPlaintextAndCanBeRemovedAfterAck() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-ipfix-spool");
        String key = "11".repeat(32);
        EncryptedSpool spool =
                new EncryptedSpool(directory.toString(), key, 1024 * 1024);
        String secret = "{\"eventId\":\"plaintext-secret-marker\",\"provenance\":\"REAL\"}";
        spool.enqueue("batch-1", secret);

        Path file;
        try (var files = Files.list(directory)) {
            file = files.filter(path -> path.toString().endsWith(".enc"))
                    .findFirst().orElseThrow();
        }
        assertTrue(Files.exists(file));
        byte[] ciphertext = Files.readAllBytes(file);
        assertFalse(new String(ciphertext, StandardCharsets.UTF_8)
                .contains("plaintext-secret-marker"));

        spool.acknowledge("batch-1");
        assertFalse(Files.exists(file));
    }

    @Test
    void spoolUsesFilesystemSafeNamesForOpaqueBatchIds() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-ipfix-spool");
        EncryptedSpool spool =
                new EncryptedSpool(directory.toString(), "33".repeat(32), 1024);
        assertDoesNotThrow(() -> spool.enqueue("ipfix:0123456789abcdef", "{}"));
        try (var files = Files.list(directory)) {
            Path file = files.filter(path -> path.toString().endsWith(".enc"))
                    .findFirst().orElseThrow();
            assertTrue(file.getFileName().toString().matches("[0-9a-f]{64}\\.enc"));
        }
    }

    @Test
    void spoolRejectsCapacityExhaustion() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-ipfix-spool");
        EncryptedSpool spool =
                new EncryptedSpool(directory.toString(), "22".repeat(32), 32);
        assertThrows(EncryptedSpool.CapacityExceededException.class,
                () -> spool.enqueue("too-large",
                        "{\"eventId\":\"this-payload-is-larger-than-the-spool-limit\"}"));
    }

    @Test
    void sharedSpoolRejectsDifferentKeysOrCapacityWithoutCountingPolicyMetadata()
            throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-spool-shared-policy");
        EncryptedSpool spool =
                new EncryptedSpool(directory.toString(), "12".repeat(32), 29);
        spool.enqueue("policy-boundary", "x");

        assertEquals(29, spool.sizeBytes());
        assertTrue(Files.size(directory.resolve(".cybnexis-spool.policy")) > 0);
        assertThrows(IllegalStateException.class,
                () -> new EncryptedSpool(directory.toString(), "12".repeat(32), 30));
        assertThrows(IllegalStateException.class,
                () -> new EncryptedSpool(directory.toString(), "13".repeat(32), 29));
        assertEquals(29, spool.sizeBytes());
    }

    @Test
    void categorizesEncryptionFailureWithoutCreatingSpoolRecord() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-spool-encryption");
        EncryptedSpool spool = new EncryptedSpool(
                directory.toString(), "22".repeat(32), 1024,
                (key, json) -> {
                    throw new GeneralSecurityException("injected encryption failure");
                },
                (temporary, record) -> Files.write(temporary, record),
                (temporary, target) -> Files.move(
                        temporary, target, StandardCopyOption.REPLACE_EXISTING));

        EncryptedSpool.AdmissionException failure = assertThrows(
                EncryptedSpool.AdmissionException.class,
                () -> spool.enqueue("encryption-failure", "{}"));
        assertEquals(EncryptedSpool.AdmissionFailure.ENCRYPTION,
                failure.failure());
        assertEquals(0, spool.backlogBytes());
    }

    @Test
    void categorizesTemporaryFileWriteFailure() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-spool-temp-write");
        EncryptedSpool spool = new EncryptedSpool(
                directory.toString(), "22".repeat(32), 1024,
                EncryptedSpoolTest::encryptForTest,
                (temporary, record) -> {
                    throw new IOException("injected temporary write failure");
                },
                (temporary, target) -> Files.move(
                        temporary, target, StandardCopyOption.REPLACE_EXISTING));

        EncryptedSpool.AdmissionException failure = assertThrows(
                EncryptedSpool.AdmissionException.class,
                () -> spool.enqueue("temp-write-failure", "{}"));
        assertEquals(EncryptedSpool.AdmissionFailure.TEMPORARY_WRITE,
                failure.failure());
        assertEquals(0, spool.backlogBytes());
    }

    @Test
    void categorizesFinalDiskIoFailure() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-spool-move-failure");
        EncryptedSpool spool = new EncryptedSpool(
                directory.toString(), "22".repeat(32), 1024,
                EncryptedSpoolTest::encryptForTest,
                (temporary, record) -> Files.write(temporary, record),
                (temporary, target) -> {
                    throw new IOException("injected final move failure");
                });

        EncryptedSpool.AdmissionException failure = assertThrows(
                EncryptedSpool.AdmissionException.class,
                () -> spool.enqueue("move-failure", "{}"));
        assertEquals(EncryptedSpool.AdmissionFailure.DISK_IO,
                failure.failure());
        assertEquals(0, spool.backlogBytes());
    }

    @Test
    void categorizesSpoolDirectoryIoFailure() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-spool-directory-io");
        EncryptedSpool spool =
                new EncryptedSpool(directory.toString(), "22".repeat(32), 1024);
        Files.delete(directory.resolve(".cybnexis-spool.policy"));
        Files.delete(directory.resolve(".cybnexis-spool.lock"));
        Files.delete(directory);
        Files.write(directory, new byte[] {1});

        EncryptedSpool.AdmissionException failure = assertThrows(
                EncryptedSpool.AdmissionException.class,
                () -> spool.enqueue("directory-io-failure", "{}"));
        assertEquals(EncryptedSpool.AdmissionFailure.DISK_IO, failure.failure());
    }

    @Test
    void corruptedSpoolRecordIsQuarantinedAndNotRepeated() throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        Path directory = Files.createTempDirectory("cybnexis-ipfix-spool-corrupt");
        EncryptedSpool spool =
                new EncryptedSpool(directory.toString(), "44".repeat(32), 1024);
        spool.enqueue("corrupt-batch", "{\"batchId\":\"corrupt-batch\",\"checksum\":\""
                + "aa".repeat(32) + "\",\"events\":[]}");
        Path file;
        try (var files = Files.list(directory)) {
            file = files.filter(path -> path.toString().endsWith(".enc"))
                    .findFirst().orElseThrow();
        }
        byte[] bytes = Files.readAllBytes(file);
        bytes[bytes.length - 1] ^= 1;
        Files.write(file, bytes);

        CentralIngestionClient client = new CentralIngestionClient(
                new IpfixCollectorConfig(
                        false, "127.0.0.1", 4739, 65535, 10, 1, 100,
                        java.time.Duration.ofMinutes(60),
                        "test", "test", "https://localhost:1",
                        tls.clientKeyStore().toString(), tls.password(),
                        tls.trustStore().toString(), tls.password(),
                        directory.toString(), 1024,
                        "44".repeat(32), java.util.List.of()));
        spool.replay(client);

        assertEquals(1, spool.corruptRecordCount());
        assertEquals(0, spool.backlogBytes());
    }

    @Test
    void orphanTemporaryWriteIsQuarantinedAsIncompleteCrashBoundary() throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        Path directory = Files.createTempDirectory("cybnexis-ipfix-orphan-tmp");
        EncryptedSpool spool =
                new EncryptedSpool(directory.toString(), "55".repeat(32), 1024);
        Files.write(directory.resolve("incomplete-record.enc.tmp"),
                new byte[] {1, 2, 3});

        CentralIngestionClient client = new CentralIngestionClient(
                new IpfixCollectorConfig(
                        false, "127.0.0.1", 4739, 65535, 10, 1, 100,
                        java.time.Duration.ofMinutes(60),
                        "test", "test", "https://localhost:1",
                        tls.clientKeyStore().toString(), tls.password(),
                        tls.trustStore().toString(), tls.password(),
                        directory.toString(), 1024,
                        "55".repeat(32), java.util.List.of()));
        spool.replay(client);

        assertEquals(1, spool.corruptRecordCount());
        assertFalse(Files.exists(directory.resolve("incomplete-record.enc.tmp")));
    }

    @Test
    void acknowledgedThenDeletedAndAcknowledgementLossBothRemainSafe() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-ipfix-ack-boundary");
        EncryptedSpool spool =
                new EncryptedSpool(directory.toString(), "66".repeat(32), 1024);
        String envelope = "{\"batchId\":\"ack-batch\",\"checksum\":\""
                + "77".repeat(32) + "\",\"events\":[]}";
        spool.enqueue("ack-batch", envelope);
        assertEquals(1, Files.list(directory).filter(
                path -> path.toString().endsWith(".enc")).count());

        spool.acknowledge("ack-batch");
        assertEquals(0, Files.list(directory).filter(
                path -> path.toString().endsWith(".enc")).count());

        spool.enqueue("ack-batch", envelope);
        spool.acknowledge("ack-batch");
        assertEquals(0, spool.backlogBytes());
    }

    @Test
    void capacityUsesActualEncryptedSizeIncludingNonceAndTag() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-spool-aes-overhead");
        EncryptedSpool spool = new EncryptedSpool(
                directory.toString(), "77".repeat(32), 44,
                (key, json) -> recordWithAesGcmOverhead(
                        json, 12, 16),
                (temporary, record) -> Files.write(temporary, record),
                (temporary, target) -> Files.move(
                        temporary, target, StandardCopyOption.REPLACE_EXISTING));

        spool.enqueue("aes-overhead", "0123456789abcdef");
        assertEquals(44, spool.sizeBytes());
        assertThrows(EncryptedSpool.CapacityExceededException.class,
                () -> spool.enqueue("second-record", "{}"));
    }

    @Test
    void admissionNearLimitCountsTemporaryFileAndAvoidsDoubleCountingMove() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-spool-temp-capacity");
        AtomicInteger temporaryBytesSeen = new AtomicInteger();
        EncryptedSpool spool = new EncryptedSpool(
                directory.toString(), "88".repeat(32), 36,
                (key, json) -> recordWithAesGcmOverhead(json, 12, 16),
                (temporary, record) -> Files.write(temporary, record),
                (temporary, target) -> {
                    temporaryBytesSeen.set((int) Files.size(temporary));
                    Files.move(temporary, target,
                            StandardCopyOption.REPLACE_EXISTING);
                });

        spool.enqueue("near-limit", "01234567");
        assertEquals(36, temporaryBytesSeen.get());
        assertEquals(36, spool.sizeBytes());
        assertThrows(EncryptedSpool.CapacityExceededException.class,
                () -> spool.enqueue("too-large-near-limit",
                        "012345678"));
    }

    @Test
    void failedTemporaryAndMoveWritesLeaveAccountingConsistent() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-spool-failure-accounting");
        EncryptedSpool temporaryFailure = new EncryptedSpool(
                directory.toString(), "99".repeat(32), 1024,
                (key, json) -> recordWithAesGcmOverhead(json, 12, 16),
                (temporary, record) -> {
                    Files.write(temporary, record);
                    throw new IOException("injected partial write");
                },
                (temporary, target) -> Files.move(
                        temporary, target, StandardCopyOption.REPLACE_EXISTING));

        assertThrows(EncryptedSpool.AdmissionException.class,
                () -> temporaryFailure.enqueue("temp-failure", "{}"));
        assertEquals(1, temporaryFailure.corruptRecordCount());
        assertEquals(30, temporaryFailure.sizeBytes());

        EncryptedSpool moveFailure = new EncryptedSpool(
                directory.toString(), "99".repeat(32), 1024,
                (key, json) -> recordWithAesGcmOverhead(json, 12, 16),
                (temporary, record) -> Files.write(temporary, record),
                (temporary, target) -> {
                    throw new IOException("injected move failure");
                });
        assertThrows(EncryptedSpool.AdmissionException.class,
                () -> moveFailure.enqueue("move-failure", "{}"));
        assertEquals(2, moveFailure.corruptRecordCount());
    }

    @Test
    void quarantinedAndRestartedSpoolFilesRemainInDiskAccounting() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-spool-restart");
        EncryptedSpool first = new EncryptedSpool(
                directory.toString(), "aa".repeat(32), 1024,
                (key, json) -> recordWithAesGcmOverhead(json, 12, 16),
                (temporary, record) -> Files.write(temporary, record),
                (temporary, target) -> Files.move(
                        temporary, target, StandardCopyOption.REPLACE_EXISTING));
        first.enqueue("pending", "12345678");
        long pendingSize = first.sizeBytes();
        assertEquals(pendingSize, first.backlogBytes());

        Path enc = Files.list(directory)
                .filter(path -> path.toString().endsWith(".pending"))
                .findFirst().orElse(null);
        if (enc == null) {
            enc = Files.list(directory)
                    .filter(path -> path.toString().endsWith(".enc"))
                    .findFirst().orElseThrow();
        }
        Files.move(enc, directory.resolve("quarantined.corrupt"));

        EncryptedSpool restarted =
                new EncryptedSpool(directory.toString(), "aa".repeat(32), 1024);
        assertEquals(pendingSize, restarted.sizeBytes());
        assertEquals(0, restarted.backlogBytes());
        assertEquals(1, restarted.corruptRecordCount());
    }

    @Test
    void concurrentAdmissionsRespectBoundaryExactlyOnce() throws Exception {
        Path directory = Files.createTempDirectory("cybnexis-spool-concurrent");
        EncryptedSpool spool = new EncryptedSpool(
                directory.toString(), "bb".repeat(32), 44,
                (key, json) -> recordWithAesGcmOverhead(json, 12, 16),
                (temporary, record) -> Files.write(temporary, record),
                (temporary, target) -> Files.move(
                        temporary, target, StandardCopyOption.REPLACE_EXISTING));

        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        AtomicInteger admitted = new AtomicInteger();
        AtomicInteger capacityRejected = new AtomicInteger();
        Future<?> first = executor.submit(() -> {
            ready.countDown();
            try {
                ready.await();
                spool.enqueue("concurrent-a", "0123456789abcdef");
                admitted.incrementAndGet();
            } catch (EncryptedSpool.CapacityExceededException ex) {
                capacityRejected.incrementAndGet();
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        });
        Future<?> second = executor.submit(() -> {
            ready.countDown();
            try {
                ready.await();
                spool.enqueue("concurrent-b", "fedcba9876543210");
                admitted.incrementAndGet();
            } catch (EncryptedSpool.CapacityExceededException ex) {
                capacityRejected.incrementAndGet();
            } catch (Exception ex) {
                throw new RuntimeException(ex);
            }
        });
        first.get();
        second.get();
        executor.shutdown();

        assertEquals(1, admitted.get());
        assertEquals(1, capacityRejected.get());
        assertEquals(44, spool.sizeBytes());
    }

    private static byte[] recordWithAesGcmOverhead(
            String json, int nonceLength, int tagLength) {
        byte[] plaintext = json.getBytes(StandardCharsets.UTF_8);
        return new byte[nonceLength + plaintext.length + tagLength];
    }

    private static byte[] encryptForTest(
            javax.crypto.SecretKey key, String json)
            throws GeneralSecurityException {
        javax.crypto.Cipher cipher =
                javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
        byte[] nonce = new byte[12];
        new java.security.SecureRandom().nextBytes(nonce);
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key,
                new javax.crypto.spec.GCMParameterSpec(128, nonce));
        byte[] ciphertext = cipher.doFinal(
                json.getBytes(StandardCharsets.UTF_8));
        byte[] record = new byte[nonce.length + ciphertext.length];
        System.arraycopy(nonce, 0, record, 0, nonce.length);
        System.arraycopy(ciphertext, 0, record, nonce.length, ciphertext.length);
        return record;
    }
}
