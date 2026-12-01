package com.cybnexis.collector.ipfix;

import com.cybnexis.collector.TelemetryProvenance;
import com.cybnexis.collector.testing.TestHttpsServer;
import com.cybnexis.collector.testing.TlsTestMaterial;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetAddress;
import java.net.DatagramSocket;
import java.net.DatagramPacket;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class IpfixUdpListenerTest {

    @Test
    void reportsSpoolCapacityRejectionWithoutCountingPersistenceOrDelivery(
            @TempDir Path tempDirectory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        int udpPort;
        try (DatagramSocket probe = new DatagramSocket(0)) {
            udpPort = probe.getLocalPort();
        }
        IpfixCollectorConfig config = new IpfixCollectorConfig(
                true, "127.0.0.1", udpPort, 1400, 8, 1, 100,
                Duration.ofMinutes(60), "capacity-test", "capacity-deployment",
                "https://localhost:1", tls.clientKeyStore().toString(),
                tls.password(), tls.trustStore().toString(), tls.password(),
                tempDirectory.resolve("capacity-spool").toString(),
                1, "71".repeat(32),
                List.of(new ExporterRegistry.ExporterRegistration(
                        "127.0.0.1/32", true)));

        try (IpfixUdpListener listener = new IpfixUdpListener(config);
             DatagramSocket exporter = new DatagramSocket()) {
            listener.start();
            InetSocketAddress destination =
                    new InetSocketAddress(InetAddress.getByName("127.0.0.1"), udpPort);
            byte[] template = templateMessage();
            exporter.send(new DatagramPacket(template, template.length, destination));
            byte[] data = dataMessage();
            exporter.send(new DatagramPacket(data, data.length, destination));

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while ((listener.metrics().spoolCapacityRejections.get() == 0
                    || listener.metrics().rejectedPackets.get() == 0)
                    && System.nanoTime() < deadline) {
                Thread.sleep(10);
            }
            assertEquals(1, listener.metrics().spoolCapacityRejections.get());
            assertEquals(1, listener.metrics().acceptedPackets.get());
            assertEquals(1, listener.metrics().rejectedPackets.get());
            assertEquals(0, listener.metrics().persistedPackets.get());
            assertEquals(0, listener.metrics().successfulDeliveries.get());
        }
    }

    @Test
    void preservesTemplateBeforeDataOrderWithParallelWorkers(
            @TempDir Path tempDirectory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        AtomicReference<String> requestBody = new AtomicReference<>();
        AtomicReference<String> requestPath = new AtomicReference<>();
        CountDownLatch received = new CountDownLatch(1);
        TestHttpsServer central = new TestHttpsServer(tls);
        central.createContext("/", exchange -> {
            try {
                requestPath.set(exchange.getRequestURI().toString());
                String body = new String(
                        exchange.getRequestBody().readAllBytes(),
                        StandardCharsets.UTF_8);
                requestBody.set(body);
                Matcher batch = Pattern.compile("\"batchId\":\"([^\"]+)\"")
                        .matcher(body);
                Matcher checksum = Pattern.compile("\"checksum\":\"([0-9a-fA-F]{64})\"")
                        .matcher(body);
                String batchId = batch.find() ? batch.group(1) : "";
                String checksumValue = checksum.find() ? checksum.group(1) : "";
                byte[] response = ("{\"acceptedCount\":1,\"duplicateCount\":0,"
                        + "\"rejectedCount\":0,\"batchId\":\"" + batchId
                        + "\",\"checksum\":\"" + checksumValue + "\"}")
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            } finally {
                exchange.close();
                received.countDown();
            }
        });
        central.start();

        int udpPort;
        try (DatagramSocket probe = new DatagramSocket(0)) {
            udpPort = probe.getLocalPort();
        }
        String spoolKey = "02".repeat(32);
        IpfixCollectorConfig config = new IpfixCollectorConfig(
                true, "127.0.0.1", udpPort, 1400, 16, 4, 100,
                Duration.ofMinutes(60), "test-collector", "test-deployment",
                central.baseUrl(), tls.clientKeyStore().toString(),
                tls.password(), tls.trustStore().toString(), tls.password(),
                tempDirectory.resolve("ordered-spool").toString(),
                4096, spoolKey,
                List.of(new ExporterRegistry.ExporterRegistration(
                        "127.0.0.1/32", true)),
                TelemetryProvenance.SIMULATION);

        try (IpfixUdpListener listener = new IpfixUdpListener(config);
             DatagramSocket exporter = new DatagramSocket()) {
            listener.start();
            InetSocketAddress destination =
                    new InetSocketAddress(InetAddress.getByName("127.0.0.1"), udpPort);
            byte[] template = templateMessage();
            exporter.send(new DatagramPacket(
                    template, template.length, destination));
            byte[] data = dataMessage();
            exporter.send(new DatagramPacket(
                    data, data.length, destination));

            assertTrue(received.await(5, TimeUnit.SECONDS),
                    () -> "datagrams=" + listener.metrics().datagramsReceived.get()
                            + ", decoded=" + listener.metrics().decodedRecords.get()
                            + ", unknownTemplates=" + listener.metrics().unknownTemplates.get()
                            + ", unauthorized="
                            + listener.metrics().unauthorizedExporters.get()
                            + ", malformed=" + listener.metrics().malformedMessages.get()
                            + ", deliveryFailures="
                            + listener.metrics().deliveryFailures.get()
                            + ", requestPath=" + requestPath.get()
                            + ", queueDepth=" + listener.queueDepth());
            assertNotNull(requestBody.get());
            assertTrue(requestBody.get().contains("\"provenance\":\"SIMULATION\""));
            assertTrue(requestBody.get().contains("\"collectorId\":\"test-collector\""));
            assertTrue(requestBody.get().contains("\"sourceAddress\":\"192.0.2.10\""));
            assertTrue(requestBody.get().contains("\"destinationAddress\":\"198.51.100.20\""));
            long deliveryDeadline = System.nanoTime()
                    + TimeUnit.SECONDS.toNanos(2);
            while (listener.metrics().successfulDeliveries.get() == 0
                    && System.nanoTime() < deliveryDeadline) {
                Thread.sleep(10);
            }
            assertEquals(1, listener.metrics().persistedPackets.get());
            assertEquals(1, listener.metrics().successfulDeliveries.get());
        } finally {
            central.close();
        }
    }

    @Test
    void startsAndRetainsPendingSpoolWhenCentralIsUnavailable(
            @TempDir Path tempDirectory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        int udpPort;
        try (DatagramSocket socket = new DatagramSocket(0)) {
            udpPort = socket.getLocalPort();
        }
        int centralPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            centralPort = socket.getLocalPort();
        }
        String spoolKey = "01".repeat(32);
        EncryptedSpool spool = new EncryptedSpool(
                tempDirectory.resolve("spool").toString(), spoolKey, 4096);
        spool.enqueue("pending-batch", "{\"eventId\":\"pending\"}");
        IpfixCollectorConfig config = new IpfixCollectorConfig(
                true, "127.0.0.1", udpPort, 65535, 10, 1, 100,
                Duration.ofMinutes(60), "test-collector", "test-deployment",
                "https://localhost:" + centralPort,
                tls.clientKeyStore().toString(), tls.password(),
                tls.trustStore().toString(), tls.password(),
                tempDirectory.resolve("spool").toString(), 4096, spoolKey,
                List.of(new ExporterRegistry.ExporterRegistration(
                        "127.0.0.1/32", true)));

        try (IpfixUdpListener listener = new IpfixUdpListener(config)) {
            assertDoesNotThrow(listener::start);
            assertTrue(listener.isRunning());
            assertTrue(listener.metrics().deliveryFailures.get() > 0);
            assertTrue(spool.sizeBytes() > 0);
        }
    }

    @Test
    void boundedSustainedLoopbackLoadRetainsCountersAndBacklog(
            @TempDir Path tempDirectory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        TestHttpsServer central = new TestHttpsServer(tls);
        central.createContext("/", exchange -> {
            String body = new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            Matcher batch = Pattern.compile("\"batchId\":\"([^\"]+)\"").matcher(body);
            Matcher checksum = Pattern.compile("\"checksum\":\"([0-9a-fA-F]{64})\"")
                    .matcher(body);
            String batchId = batch.find() ? batch.group(1) : "";
            String checksumValue = checksum.find() ? checksum.group(1) : "";
            byte[] response = ("{\"acceptedCount\":1,\"duplicateCount\":0,"
                    + "\"rejectedCount\":0,\"batchId\":\"" + batchId
                    + "\",\"checksum\":\"" + checksumValue + "\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        central.start();

        int udpPort;
        try (DatagramSocket probe = new DatagramSocket(0)) {
            udpPort = probe.getLocalPort();
        }
        IpfixCollectorConfig config = new IpfixCollectorConfig(
                true, "127.0.0.1", udpPort, 1400, 32, 2, 100,
                Duration.ofMinutes(60), "load-test-collector",
                "load-test-deployment",
                central.baseUrl(), tls.clientKeyStore().toString(),
                tls.password(), tls.trustStore().toString(), tls.password(),
                tempDirectory.resolve("load-spool").toString(),
                65536, "67".repeat(32),
                List.of(new ExporterRegistry.ExporterRegistration(
                        "127.0.0.1/32", true)));

        long started = System.nanoTime();
        try (IpfixUdpListener listener = new IpfixUdpListener(config);
             DatagramSocket exporter = new DatagramSocket()) {
            listener.start();
            InetSocketAddress destination =
                    new InetSocketAddress(InetAddress.getByName("127.0.0.1"), udpPort);
            exporter.send(new DatagramPacket(
                    templateMessage(), templateMessage().length, destination));
            for (int i = 1; i <= 200; i++) {
                byte[] data = dataMessageAt(i);
                exporter.send(new DatagramPacket(
                        data, data.length, destination));
            }
            Thread.sleep(750);
            long elapsedMillis =
                    (System.nanoTime() - started) / 1_000_000L;
            assertTrue(listener.metrics().datagramsReceived.get() >= 201,
                    "received=" + listener.metrics().datagramsReceived.get());
            assertTrue(listener.metrics().acceptedPackets.get() >= 1,
                    "accepted=" + listener.metrics().acceptedPackets.get());
            assertTrue(listener.queueDepth() <= 32);
            System.out.println("IPFIX_LOAD_RESULT packets="
                    + listener.metrics().datagramsReceived.get()
                    + " durationMs=" + elapsedMillis
                    + " rejected=" + listener.metrics().rejectedPackets.get()
                    + " queueDrops=" + listener.metrics().queueDrops.get()
                    + " accepted=" + listener.metrics().acceptedPackets.get()
                    + " persisted=" + listener.metrics().persistedPackets.get()
                    + " deliveries=" + listener.metrics().successfulDeliveries.get()
                    + " queueHighWater=" + listener.metrics().queueHighWater.get()
                    + " deliveryLatencyAvgMs="
                    + (listener.metrics().deliveryLatencySamples.get() == 0
                            ? 0
                            : listener.metrics().deliveryLatencyNanos.get()
                                    / listener.metrics().deliveryLatencySamples.get()
                                    / 1_000_000)
                    + " deliveryLatencyMaxMs="
                    + listener.metrics().deliveryLatencyMaxNanos.get() / 1_000_000
                    + " heapUsedMiB="
                    + ((Runtime.getRuntime().totalMemory()
                            - Runtime.getRuntime().freeMemory()) / 1024 / 1024));
        } finally {
            central.close();
        }
    }

    @Test
    void progressiveLoopbackRatesMeasureDropsBacklogAndRecovery(
            @TempDir Path tempDirectory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        int[] packetCounts = {20, 50, 100};
        int[] interPacketMillis = {0, 5, 10};
        for (int run = 0; run < packetCounts.length; run++) {
            TestHttpsServer central = new TestHttpsServer(tls);
            central.createContext("/", exchange -> {
                String body = new String(
                        exchange.getRequestBody().readAllBytes(),
                        StandardCharsets.UTF_8);
                Matcher batch = Pattern.compile("\"batchId\":\"([^\"]+)\"").matcher(body);
                Matcher checksum = Pattern.compile("\"checksum\":\"([0-9a-fA-F]{64})\"")
                        .matcher(body);
                String batchId = batch.find() ? batch.group(1) : "";
                String checksumValue = checksum.find() ? checksum.group(1) : "";
                byte[] response = ("{\"acceptedCount\":1,\"duplicateCount\":0,"
                        + "\"rejectedCount\":0,\"batchId\":\"" + batchId
                        + "\",\"checksum\":\"" + checksumValue + "\"}")
                        .getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
                exchange.close();
            });
            central.start();

            int udpPort;
            try (DatagramSocket probe = new DatagramSocket(0)) {
                udpPort = probe.getLocalPort();
            }
            IpfixCollectorConfig config = new IpfixCollectorConfig(
                    true, "127.0.0.1", udpPort, 1400, 32, 2, 100,
                    Duration.ofMinutes(60), "rate-test-" + run,
                    "rate-test-deployment",
                    central.baseUrl(), tls.clientKeyStore().toString(),
                    tls.password(), tls.trustStore().toString(), tls.password(),
                    tempDirectory.resolve("rate-" + run).toString(),
                    65536, "68".repeat(32),
                    List.of(new ExporterRegistry.ExporterRegistration(
                            "127.0.0.1/32", true)));
            long started = System.nanoTime();
            try (IpfixUdpListener listener = new IpfixUdpListener(config);
                 DatagramSocket exporter = new DatagramSocket()) {
                listener.start();
                InetSocketAddress destination =
                        new InetSocketAddress(InetAddress.getByName("127.0.0.1"),
                                udpPort);
                byte[] template = templateMessage();
                exporter.send(new DatagramPacket(
                        template, template.length, destination));
                for (int i = 1; i <= packetCounts[run]; i++) {
                    byte[] data = dataMessageAt(i);
                    exporter.send(new DatagramPacket(
                            data, data.length, destination));
                    if (interPacketMillis[run] > 0) {
                        Thread.sleep(interPacketMillis[run]);
                    }
                }
                Thread.sleep(750);
                long elapsedMillis =
                        (System.nanoTime() - started) / 1_000_000L;
                long spoolBacklog = listener.spoolBacklogBytes();
                System.out.println("IPFIX_PROGRESSIVE_RUN run=" + run
                        + " submitted=" + (packetCounts[run] + 1)
                        + " interPacketMs=" + interPacketMillis[run]
                        + " received=" + listener.metrics().datagramsReceived.get()
                        + " accepted=" + listener.metrics().acceptedPackets.get()
                        + " rejected=" + listener.metrics().rejectedPackets.get()
                        + " queueDrops=" + listener.metrics().queueDrops.get()
                        + " persisted=" + listener.metrics().persistedPackets.get()
                        + " successful=" + listener.metrics().successfulDeliveries.get()
                        + " queueHighWater=" + listener.metrics().queueHighWater.get()
                        + " spoolBacklogBytes=" + spoolBacklog
                        + " elapsedMs=" + elapsedMillis
                        + " heapUsedMiB="
                        + ((Runtime.getRuntime().totalMemory()
                                - Runtime.getRuntime().freeMemory()) / 1024 / 1024));
            } finally {
                central.close();
            }
        }
    }

    @Test
    void boundedOutageRetainsSpoolAndRecoversWhenCentralRestarts(
            @TempDir Path tempDirectory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        AtomicBoolean centralAvailable = new AtomicBoolean(false);
        AtomicInteger outageRequests = new AtomicInteger();
        TestHttpsServer central = new TestHttpsServer(tls);
        central.createContext("/", exchange -> {
            if (!centralAvailable.get()) {
                outageRequests.incrementAndGet();
                exchange.getRequestBody().readAllBytes();
                exchange.sendResponseHeaders(503, -1);
                exchange.close();
                return;
            }
            String body = new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            Matcher batch = Pattern.compile("\"batchId\":\"([^\"]+)\"").matcher(body);
            Matcher checksum = Pattern.compile("\"checksum\":\"([0-9a-fA-F]{64})\"")
                    .matcher(body);
            String batchId = batch.find() ? batch.group(1) : "";
            String checksumValue = checksum.find() ? checksum.group(1) : "";
            byte[] response = ("{\"acceptedCount\":1,\"duplicateCount\":0,"
                    + "\"rejectedCount\":0,\"batchId\":\"" + batchId
                    + "\",\"checksum\":\"" + checksumValue + "\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        central.start();
        int centralPort = central.port();
        int udpPort;
        try (DatagramSocket socket = new DatagramSocket(0)) {
            udpPort = socket.getLocalPort();
        }
        IpfixCollectorConfig config = new IpfixCollectorConfig(
                true, "127.0.0.1", udpPort, 1400, 32, 2, 100,
                Duration.ofMinutes(60), "outage-test-collector",
                "outage-test-deployment",
                central.baseUrl(), tls.clientKeyStore().toString(),
                tls.password(), tls.trustStore().toString(), tls.password(),
                tempDirectory.resolve("outage-spool").toString(),
                65536, "69".repeat(32),
                List.of(new ExporterRegistry.ExporterRegistration(
                        "127.0.0.1/32", true)));

        try (IpfixUdpListener listener = new IpfixUdpListener(config);
             DatagramSocket exporter = new DatagramSocket()) {
            listener.start();
            InetSocketAddress destination =
                    new InetSocketAddress(InetAddress.getByName("127.0.0.1"),
                            udpPort);
            exporter.send(new DatagramPacket(
                    templateMessage(), templateMessage().length, destination));
            for (int i = 1; i <= 20; i++) {
                byte[] data = dataMessageAt(i);
                exporter.send(new DatagramPacket(
                        data, data.length, destination));
                Thread.sleep(5);
            }
            long beforeRecovery = 0;
            long processingDeadline =
                    System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while ((listener.metrics().datagramsReceived.get() < 21
                    || listener.metrics().acceptedPackets.get()
                            + listener.metrics().rejectedPackets.get()
                            < listener.metrics().datagramsReceived.get()
                    || listener.queueDepth() > 0
                    || outageRequests.get()
                            != listener.metrics().persistedPackets.get()
                    || listener.metrics().persistedPackets.get() == 0)
                    && System.nanoTime() < processingDeadline) {
                beforeRecovery = listener.spoolBacklogBytes();
                Thread.sleep(10);
            }
            beforeRecovery = listener.spoolBacklogBytes();
            assertTrue(listener.metrics().persistedPackets.get() > 0,
                    "Expected the test exporter to persist at least one event.");
            assertEquals(listener.metrics().persistedPackets.get(),
                    outageRequests.get(),
                    "Every persisted event must receive the simulated outage response.");
            assertEquals(0, listener.metrics().successfulDeliveries.get(),
                    "No delivery should succeed before the simulated central recovery.");
            assertTrue(beforeRecovery > 0,
                    "Expected pending encrypted records after retryable failures.");
            centralAvailable.set(true);
            Thread.sleep(11_000);
            long afterRecovery = listener.spoolBacklogBytes();
            assertEquals(0, afterRecovery);
            System.out.println("IPFIX_OUTAGE_RESULT backlogBefore="
                    + beforeRecovery + " backlogAfter=" + afterRecovery
                    + " successful=" + listener.metrics().successfulDeliveries.get()
                    + " deliveryFailures=" + listener.metrics().deliveryFailures.get());
        } finally {
            central.close();
        }
    }

    private byte[] dataMessageAt(int sequence) {
        ByteBuffer buffer = ByteBuffer.allocate(41).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 10).putShort((short) 41)
                .putInt(1700000000).putInt(sequence).putInt(7);
        buffer.putShort((short) 256).putShort((short) 25);
        buffer.put(new byte[] {(byte) 192, 0, 2, 10});
        buffer.put(new byte[] {(byte) 198, 51, 100, 20});
        buffer.putShort((short) 12345).putShort((short) 443);
        buffer.put((byte) 6).putLong(12);
        return buffer.array();
    }

    private byte[] templateMessage() {
        ByteBuffer buffer = ByteBuffer.allocate(48).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 10).putShort((short) 48)
                .putInt(1700000000).putInt(0).putInt(7);
        buffer.putShort((short) 2).putShort((short) 32);
        buffer.putShort((short) 256).putShort((short) 6);
        buffer.putShort((short) 8).putShort((short) 4);
        buffer.putShort((short) 12).putShort((short) 4);
        buffer.putShort((short) 7).putShort((short) 2);
        buffer.putShort((short) 11).putShort((short) 2);
        buffer.putShort((short) 4).putShort((short) 1);
        buffer.putShort((short) 2).putShort((short) 8);
        return buffer.array();
    }

    private byte[] dataMessage() {
        ByteBuffer buffer = ByteBuffer.allocate(41).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 10).putShort((short) 41)
                .putInt(1700000000).putInt(0).putInt(7);
        buffer.putShort((short) 256).putShort((short) 25);
        buffer.put(new byte[] {(byte) 192, 0, 2, 10});
        buffer.put(new byte[] {(byte) 198, 51, 100, 20});
        buffer.putShort((short) 12345).putShort((short) 443);
        buffer.put((byte) 6).putLong(12);
        return buffer.array();
    }
}
