package com.cybnexis.collector.syslog;

import com.cybnexis.collector.ipfix.ExporterRegistry;
import com.cybnexis.collector.testing.TestHttpsServer;
import com.cybnexis.collector.testing.TlsTestMaterial;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class SyslogUdpListenerTest {
    private static final String ACK_PATH = "/api/v1/collector/syslog/batches";
    private static final String KEY = "11".repeat(32);

    @TempDir
    Path tempDirectory;

    @Test
    void allowlistedDatagramIsNormalizedAndDelivered() throws Exception {
        AtomicReference<String> received = new AtomicReference<>();
        TestHttpsServer central = central((body) -> {
            received.set(body);
            return 200;
        });
        SyslogUdpListener listener = null;
        try {
            int port = freeUdpPort();
            listener = new SyslogUdpListener(config(
                    port, centralUrl(central), tempDirectory.resolve("spool"),
                    16, 1, "127.0.0.1", "SIMULATION"));
            listener.start();
            SyslogUdpListener active = listener;
            send(port, "<165>1 2023-10-11T22:14:15Z host app 17 ID "
                    + "[meta k=\"v\"] test message");

            await(() -> active.metrics().successfulDeliveries.get() == 1);
            String body = received.get();
            assertNotNull(body);
            assertTrue(body.contains("\"eventType\":\"SYSLOG_RFC5424\""));
            assertTrue(body.contains("\"sourceKind\":\"SYSLOG\""));
            assertTrue(body.contains("\"syslogFacility\":\"20\""));
            assertTrue(body.contains("\"syslogSeverity\":\"5\""));
            assertTrue(body.contains("\"exporterIdentity\":\"host\""));
            assertTrue(body.contains("\"protocol\":\"UDP\""));
            assertTrue(body.contains("\"provenance\":\"SIMULATION\""));
            assertTrue(body.contains("\"message\":\"test message\""));
            assertTrue(body.contains(
                    "\\\"elements\\\":[{\\\"id\\\":\\\"meta\\\""));
            assertEquals(1, listener.metrics().acceptedPackets.get());
            assertEquals(1, listener.metrics().persistedPackets.get());
            assertEquals(1, listener.metrics().successfulDeliveries.get());
        } finally {
            if (listener != null) listener.close();
            central.close();
        }
    }

    @Test
    void rejectsNonAllowlistedSource() throws Exception {
        TestHttpsServer central = central(body -> 200);
        SyslogUdpListener listener = null;
        try {
            int port = freeUdpPort();
            listener = new SyslogUdpListener(config(
                    port, centralUrl(central), tempDirectory.resolve("spool"),
                    16, 1, "192.0.2.0/24", "UNKNOWN"));
            listener.start();
            SyslogUdpListener active = listener;
            send(port, "<13>1 - host app 1 id - message");

            await(() -> active.metrics().unauthorizedExporters.get() == 1);
            assertEquals(0, listener.metrics().acceptedPackets.get());
        } finally {
            if (listener != null) listener.close();
            central.close();
        }
    }

    @Test
    void reportsSpoolCapacityRejectionWithoutCountingPersistenceOrDelivery()
            throws Exception {
        TestHttpsServer central = central(body -> 200);
        SyslogUdpListener listener = null;
        try {
            int port = freeUdpPort();
            listener = new SyslogUdpListener(config(
                    port, centralUrl(central),
                    tempDirectory.resolve("capacity-spool"), 16, 1,
                    "127.0.0.1", "SIMULATION", 1));
            listener.start();
            SyslogUdpListener active = listener;
            send(port, "<13>1 2023-10-11T22:14:15Z host app 1 id - capacity");

            await(() -> active.metrics().spoolCapacityRejections.get() == 1
                    && active.metrics().rejectedPackets.get() == 1);
            assertEquals(0, listener.metrics().acceptedPackets.get());
            assertEquals(1, listener.metrics().rejectedPackets.get());
            assertEquals(0, listener.metrics().persistedPackets.get());
            assertEquals(0, listener.metrics().successfulDeliveries.get());
        } finally {
            if (listener != null) listener.close();
            central.close();
        }
    }

    @Test
    void repeatedDatagramUsesStableEventIdentityAndAcceptsDuplicateAck()
            throws Exception {
        AtomicInteger requests = new AtomicInteger();
        AtomicReference<String> firstBody = new AtomicReference<>();
        AtomicReference<String> secondBody = new AtomicReference<>();
        TestHttpsServer central = centralReturningDuplicate(
                requests, firstBody, secondBody);
        SyslogUdpListener listener = null;
        try {
            int port = freeUdpPort();
            listener = new SyslogUdpListener(config(
                    port, centralUrl(central), tempDirectory.resolve("spool"),
                    16, 1, "127.0.0.1", "SIMULATION"));
            listener.start();
            String message =
                    "<13>1 2023-10-11T22:14:15Z host app 1 id - repeat";
            send(port, message);
            send(port, message);

            SyslogUdpListener active = listener;
            await(() -> active.metrics().successfulDeliveries.get() == 2);
            assertEquals(2, requests.get());
            assertEquals(field(firstBody.get(), "eventId"),
                    field(secondBody.get(), "eventId"));
        } finally {
            if (listener != null) listener.close();
            central.close();
        }
    }

    @Test
    void persistsOutageBacklogAndReplaysItAfterRestart() throws Exception {
        AtomicBoolean available = new AtomicBoolean(false);
        TestHttpsServer central = central(body -> available.get() ? 200 : 503);
        Path spool = tempDirectory.resolve("spool");
        int firstPort = freeUdpPort();
        SyslogUdpListener first = null;
        SyslogUdpListener restarted = null;
        try {
            first = new SyslogUdpListener(config(
                    firstPort, centralUrl(central), spool, 16, 1,
                    "127.0.0.1", "SIMULATION"));
            first.start();
            SyslogUdpListener activeFirst = first;
            send(firstPort, "<13>1 2023-10-11T22:14:15Z host app 1 id - outage");
            await(() -> activeFirst.metrics().deliveryFailures.get() > 0);
            assertTrue(first.spoolBacklogBytes() > 0);
            first.close();
            first = null;

            available.set(true);
            restarted = new SyslogUdpListener(config(
                    freeUdpPort(), centralUrl(central), spool, 16, 1,
                    "127.0.0.1", "SIMULATION"));
            restarted.start();
            SyslogUdpListener activeRestarted = restarted;
            await(() -> activeRestarted.metrics().successfulDeliveries.get() == 1);
            assertEquals(0, restarted.spoolBacklogBytes());
        } finally {
            if (first != null) first.close();
            if (restarted != null) restarted.close();
            central.close();
        }
    }

    @Test
    void boundedQueueReportsSaturationWhenDeliveryIsBlocked() throws Exception {
        CountDownLatch firstRequest = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean blockFirst = new AtomicBoolean(true);
        TestHttpsServer central = central(body -> {
            if (blockFirst.compareAndSet(true, false)) {
                firstRequest.countDown();
                try {
                    release.await(5, TimeUnit.SECONDS);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
            return 200;
        });
        SyslogUdpListener listener = null;
        try {
            int port = freeUdpPort();
            listener = new SyslogUdpListener(config(
                    port, centralUrl(central), tempDirectory.resolve("spool"),
                    1, 1, "127.0.0.1", "SIMULATION"));
            listener.start();
            SyslogUdpListener active = listener;
            send(port, "<13>1 2023-10-11T22:14:15Z host app 1 id - first");
            assertTrue(firstRequest.await(3, TimeUnit.SECONDS));
            for (int i = 0; i < 10; i++) {
                send(port, "<13>1 2023-10-11T22:14:15Z host app 1 id - msg-" + i);
            }
            await(() -> active.metrics().queueDrops.get() > 0);
            assertTrue(active.metrics().queueHighWater.get() <= 1);
        } finally {
            release.countDown();
            if (listener != null) listener.close();
            central.close();
        }
    }

    private SyslogConfig config(
            int port,
            String centralUrl,
            Path spool,
            int queueCapacity,
            int workers,
            String allowlist,
            String provenance) throws Exception {
        return config(port, centralUrl, spool, queueCapacity, workers,
                allowlist, provenance, 1024 * 1024);
    }

    private SyslogConfig config(
            int port,
            String centralUrl,
            Path spool,
            int queueCapacity,
            int workers,
            String allowlist,
            String provenance,
            long maxSpoolBytes) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        return new SyslogConfig(
                true, "127.0.0.1", port, 8192, queueCapacity, workers,
                "syslog-test", "deployment-test", centralUrl,
                tls.clientKeyStore().toString(), tls.password(),
                tls.trustStore().toString(), tls.password(),
                spool.toString(), maxSpoolBytes, KEY,
                provenance,
                List.of(new ExporterRegistry.ExporterRegistration(allowlist, true)));
    }

    private TestHttpsServer central(Responder responder) throws Exception {
        TestHttpsServer server = new TestHttpsServer(TlsTestMaterial.shared());
        server.createContext(ACK_PATH, exchange -> {
            String request = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int status = responder.respond(request);
            byte[] body = status >= 200 && status < 300
                    ? ack(request).getBytes(StandardCharsets.UTF_8)
                    : "{}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        return server;
    }

    private TestHttpsServer centralReturningDuplicate(
            AtomicInteger requests,
            AtomicReference<String> firstBody,
            AtomicReference<String> secondBody) throws Exception {
        TestHttpsServer server = new TestHttpsServer(TlsTestMaterial.shared());
        server.createContext(ACK_PATH, exchange -> {
            String request = new String(
                    exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int count = requests.incrementAndGet();
            if (count == 1) firstBody.set(request);
            if (count == 2) secondBody.set(request);
            String outcome = count == 1
                    ? "\"acceptedCount\":1,\"duplicateCount\":0"
                    : "\"acceptedCount\":0,\"duplicateCount\":1";
            String body = "{" + outcome + ",\"rejectedCount\":0,"
                    + "\"batchId\":\"" + field(request, "batchId") + "\","
                    + "\"checksum\":\"" + field(request, "checksum") + "\"}";
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return server;
    }

    private String ack(String request) {
        String batchId = field(request, "batchId");
        String checksum = field(request, "checksum");
        return "{\"acceptedCount\":1,\"duplicateCount\":0,\"rejectedCount\":0,"
                + "\"batchId\":\"" + batchId + "\",\"checksum\":\"" + checksum + "\"}";
    }

    private String field(String json, String name) {
        Matcher matcher = Pattern.compile(
                "\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        if (!matcher.find()) throw new IllegalArgumentException("Missing " + name);
        return matcher.group(1);
    }

    private String centralUrl(TestHttpsServer server) {
        return server.baseUrl();
    }

    private int freeUdpPort() throws IOException {
        try (DatagramSocket socket = new DatagramSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private void send(int port, String message) throws IOException {
        byte[] bytes = message.getBytes(StandardCharsets.UTF_8);
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.send(new DatagramPacket(
                    bytes, bytes.length, InetAddress.getByName("127.0.0.1"), port));
        }
    }

    private void await(Check check) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
        while (System.nanoTime() < deadline) {
            if (check.ok()) return;
            Thread.sleep(10);
        }
        assertTrue(check.ok(), "Timed out waiting for listener condition.");
    }

    @FunctionalInterface
    private interface Check {
        boolean ok() throws Exception;
    }

    @FunctionalInterface
    private interface Responder {
        int respond(String request);
    }
}
