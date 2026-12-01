package com.cybnexis.collector.ipfix;

import com.cybnexis.collector.testing.TestHttpsServer;
import com.cybnexis.collector.testing.TlsTestMaterial;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class EncryptedSpoolCrossProcessTest {
    private static final String KEY = "ab".repeat(32);
    private static final String WORKER =
            "com.cybnexis.collector.ipfix.SpoolProcessWorker";

    @Test
    void independentProcessesCannotBothAdmitAtTheCapacityBoundary(
            @TempDir Path directory) throws Exception {
        Path gate = directory.resolve("start");
        Process first = worker("admit", directory.toString(), KEY, "29",
                "process-a", gate.toString());
        Process second = worker("admit", directory.toString(), KEY, "29",
                "process-b", gate.toString());
        Files.createFile(gate);

        String firstOutput = finish(first);
        String secondOutput = finish(second);
        assertEquals(1, count(firstOutput + secondOutput, "ADMITTED"));
        assertEquals(1, count(firstOutput + secondOutput, "CAPACITY"));
        EncryptedSpool spool = new EncryptedSpool(directory.toString(), KEY, 29);
        assertEquals(1, spool.backlogRecordCount());
        assertEquals(29, spool.sizeBytes());
    }

    @Test
    void concurrentIndependentWritersRetainEveryRecordAndExcludeLockMetadata(
            @TempDir Path directory) throws Exception {
        Path gate = directory.resolve("start");
        Process first = worker("write-many", directory.toString(), KEY, "100000",
                "40", gate.toString(), "writer-a");
        Process second = worker("write-many", directory.toString(), KEY, "100000",
                "40", gate.toString(), "writer-b");
        Files.createFile(gate);

        assertTrue(finish(first).contains("WROTE 40"));
        assertTrue(finish(second).contains("WROTE 40"));
        EncryptedSpool spool = new EncryptedSpool(directory.toString(), KEY, 100000);
        assertEquals(80, spool.backlogRecordCount());
        long recordBytes = spool.sizeBytes();
        assertTrue(recordBytes <= 100000);
        Path lockFile = directory.resolve(".cybnexis-spool.lock");
        Files.write(lockFile, new byte[256], StandardOpenOption.APPEND);
        assertEquals(recordBytes, spool.sizeBytes());
    }

    @Test
    void concurrentReplayProcessesDeliverOneRecordOnlyOnce(
            @TempDir Path directory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        CountDownLatch requestStarted = new CountDownLatch(1);
        CountDownLatch releaseResponse = new CountDownLatch(1);
        AtomicInteger requests = new AtomicInteger();
        TestHttpsServer central =
                centralServer(requests, requestStarted, releaseResponse, tls);
        try {
            EncryptedSpool spool = new EncryptedSpool(directory.toString(), KEY, 4096);
            spool.enqueue("replay-once", envelope("replay-once"));
            String centralUrl = central.baseUrl();
            Process first = worker("replay", directory.toString(), KEY, "4096",
                    centralUrl);
            assertTrue(requestStarted.await(15, TimeUnit.SECONDS));
            Process second = worker("replay", directory.toString(), KEY, "4096",
                    centralUrl);
            releaseResponse.countDown();

            assertTrue(finish(first).contains("REPLAYED 1"));
            assertTrue(finish(second).contains("REPLAYED 0"));
            assertEquals(1, requests.get());
            assertEquals(0, spool.backlogRecordCount());
        } finally {
            releaseResponse.countDown();
            central.close();
        }
    }

    @Test
    void concurrentAcknowledgementDoesNotRestoreOrDeleteAChangedRecord(
            @TempDir Path directory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        CountDownLatch requestStarted = new CountDownLatch(1);
        CountDownLatch releaseResponse = new CountDownLatch(1);
        AtomicInteger requests = new AtomicInteger();
        TestHttpsServer central =
                centralServer(requests, requestStarted, releaseResponse, tls);
        try {
            EncryptedSpool spool = new EncryptedSpool(directory.toString(), KEY, 4096);
            spool.enqueue("ack-race", envelope("ack-race"));
            Process replay = worker("replay", directory.toString(), KEY, "4096",
                    central.baseUrl());
            assertTrue(requestStarted.await(15, TimeUnit.SECONDS));

            Process ack = worker("ack", directory.toString(), KEY, "4096", "ack-race");
            assertTrue(finish(ack).contains("ACKNOWLEDGED"));
            releaseResponse.countDown();

            assertTrue(finish(replay).contains("REPLAYED 1"));
            assertEquals(1, requests.get());
            assertEquals(0, spool.backlogRecordCount());
        } finally {
            releaseResponse.countDown();
            central.close();
        }
    }

    @Test
    void operatingSystemReleasesDirectoryLockAfterHolderProcessIsKilled(
            @TempDir Path directory) throws Exception {
        Path ready = directory.resolve("held");
        Process holder = worker("hold-lock", directory.toString(), ready.toString());
        EncryptedSpool spool = new EncryptedSpool(directory.toString(), KEY, 4096);
        try {
            long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
            while (!Files.exists(ready) && System.nanoTime() < deadline) {
                Thread.sleep(10);
            }
            assertTrue(Files.exists(ready), "child process did not acquire the OS lock");
            long start = System.nanoTime();
            EncryptedSpool.AdmissionException timeout = assertThrows(
                    EncryptedSpool.AdmissionException.class,
                    () -> spool.enqueue("should-time-out", "held"));
            assertEquals(EncryptedSpool.AdmissionFailure.LOCK, timeout.failure());
            assertTrue(Duration.ofNanos(System.nanoTime() - start).toSeconds() < 12);
        } finally {
            holder.destroyForcibly();
            assertTrue(holder.waitFor(5, TimeUnit.SECONDS));
        }

        assertDoesNotThrow(() -> spool.enqueue("after-crash", "recovered"));
        assertEquals(1, spool.backlogRecordCount());
    }

    @Test
    void restartQuarantinesAndAccountsForTemporaryFileLeftByKilledWriter(
            @TempDir Path directory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        Path ready = directory.resolve("temporary-written");
        Process writer = worker("hold-temp", directory.toString(), KEY,
                "128", ready.toString());
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (!Files.exists(ready) && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        assertTrue(Files.exists(ready), "child process did not reach temporary-file phase");
        writer.destroyForcibly();
        assertTrue(writer.waitFor(5, TimeUnit.SECONDS));

        EncryptedSpool restarted =
                new EncryptedSpool(directory.toString(), KEY, 128);
        assertEquals(64, restarted.sizeBytes());
        IpfixCollectorConfig config = new IpfixCollectorConfig(
                true, "127.0.0.1", 4739, 65535, 10, 1, 100,
                Duration.ofMinutes(60), "process-test", "process-deployment",
                "https://localhost:1", tls.clientKeyStore().toString(),
                tls.password(), tls.trustStore().toString(), tls.password(),
                directory.toString(), 128, KEY, java.util.List.of());
        restarted.replay(new CentralIngestionClient(config));
        assertEquals(1, restarted.corruptRecordCount());
        assertEquals(64, restarted.sizeBytes());
        assertEquals(0, restarted.backlogRecordCount());
    }

    private TestHttpsServer centralServer(
            AtomicInteger requests, CountDownLatch requestStarted,
            CountDownLatch releaseResponse, TlsTestMaterial tls) throws Exception {
        TestHttpsServer server = new TestHttpsServer(tls);
        server.createContext("/api/v1/collector/ipfix/batches", exchange -> {
            requests.incrementAndGet();
            String body = new String(exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            String batch = field(body, "\"batchId\":\"([^\"]+)\"");
            String checksum = field(body, "\"checksum\":\"([0-9a-fA-F]{64})\"");
            requestStarted.countDown();
            try {
                if (!releaseResponse.await(15, TimeUnit.SECONDS)) {
                    throw new IOException("test response gate timed out");
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new IOException("test response was interrupted", ex);
            }
            byte[] response = ("{\"acceptedCount\":1,\"duplicateCount\":0,"
                    + "\"rejectedCount\":0,\"batchId\":\"" + batch
                    + "\",\"checksum\":\"" + checksum + "\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        return server;
    }

    private String envelope(String batchId) {
        String checksum = "cd".repeat(32);
        return "{\"batchId\":\"" + batchId + "\",\"checksum\":\""
                + checksum + "\",\"events\":[{\"eventType\":\"IPFIX_FLOW\"}]}";
    }

    private String field(String input, String expression) {
        var matcher = java.util.regex.Pattern.compile(expression).matcher(input);
        if (!matcher.find()) throw new IllegalArgumentException("Required test field missing.");
        return matcher.group(1);
    }

    private Process worker(String... arguments) throws IOException {
        String javaExecutable = Path.of(System.getProperty("java.home"), "bin",
                isWindows() ? "java.exe" : "java").toString();
        var command = new java.util.ArrayList<String>();
        command.add(javaExecutable);
        command.add("-cp");
        command.add(System.getProperty("java.class.path"));
        command.add(WORKER);
        command.addAll(java.util.List.of(arguments));
        if ("replay".equals(arguments[0])) {
            try {
                TlsTestMaterial tls = TlsTestMaterial.shared();
                command.add(tls.clientKeyStore().toString());
                command.add(tls.password());
                command.add(tls.trustStore().toString());
                command.add(tls.password());
            } catch (Exception ex) {
                throw new IOException("Unable to prepare isolated TLS test material.", ex);
            }
        }
        return new ProcessBuilder(command).redirectErrorStream(true).start();
    }

    private String finish(Process process) throws Exception {
        assertTrue(process.waitFor(30, TimeUnit.SECONDS), "child process timed out");
        String output = new String(process.getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);
        assertEquals(0, process.exitValue(), output);
        return output;
    }

    private int count(String text, String value) {
        return text.split(java.util.regex.Pattern.quote(value), -1).length - 1;
    }

    private boolean isWindows() {
        return System.getProperty("os.name").toLowerCase().contains("win");
    }
}
