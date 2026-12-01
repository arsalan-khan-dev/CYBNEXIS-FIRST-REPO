package com.cybnexis.collector.netflowv9;

import com.cybnexis.collector.ipfix.EncryptedSpool;
import com.cybnexis.collector.ipfix.ExporterRegistry;
import com.cybnexis.collector.testing.TestHttpsServer;
import com.cybnexis.collector.testing.TlsTestMaterial;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.DatagramSocket;
import java.net.DatagramPacket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

class NetflowV9UdpListenerTest {
    private static final String KEY = "42".repeat(32);

    @Test
    void successfulIngressCountsOnlyAdmittedAndDeliveredRecords(
            @TempDir Path tempDirectory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        AtomicReference<String> requestBody = new AtomicReference<>();
        TestHttpsServer central = new TestHttpsServer(tls);
        central.createContext("/", exchange -> {
            String body = new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            requestBody.set(body);
            Matcher batch = Pattern.compile("\"batchId\":\"([^\"]+)\"")
                    .matcher(body);
            Matcher checksum = Pattern.compile("\"checksum\":\"([0-9a-fA-F]{64})\"")
                    .matcher(body);
            byte[] response = ("{\"acceptedCount\":1,\"duplicateCount\":0,"
                    + "\"rejectedCount\":0,\"batchId\":\""
                    + (batch.find() ? batch.group(1) : "") + "\",\"checksum\":\""
                    + (checksum.find() ? checksum.group(1) : "") + "\"}")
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
        NetflowV9Config config = new NetflowV9Config(
                true, "127.0.0.1", udpPort, 1400, 8, 1, 100,
                Duration.ofMinutes(60), "netflow-success-test",
                "netflow-success-deployment",
                central.baseUrl(), tls.clientKeyStore().toString(),
                tls.password(), tls.trustStore().toString(), tls.password(),
                tempDirectory.resolve("success-spool").toString(),
                4096, KEY,
                List.of(new ExporterRegistry.ExporterRegistration(
                        "127.0.0.1/32", true)));

        try (NetflowV9UdpListener listener = new NetflowV9UdpListener(config);
             DatagramSocket exporter = new DatagramSocket()) {
            listener.start();
            InetSocketAddress destination =
                    new InetSocketAddress(InetAddress.getByName("127.0.0.1"), udpPort);
            byte[] template = templatePacket();
            exporter.send(new DatagramPacket(template, template.length, destination));
            byte[] data = dataPacket();
            exporter.send(new DatagramPacket(data, data.length, destination));

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while ((listener.metrics().successfulDeliveries.get() == 0
                    || listener.metrics().acceptedPackets.get() < 2)
                    && System.nanoTime() < deadline) {
                Thread.sleep(10);
            }
            assertEquals(2, listener.metrics().acceptedPackets.get());
            assertEquals(1, listener.metrics().persistedPackets.get());
            assertEquals(1, listener.metrics().successfulDeliveries.get());
            assertEquals(0, listener.metrics().spoolCapacityRejections.get());
            assertNotNull(requestBody.get());
            assertTrue(requestBody.get().contains("\"provenance\":\"UNKNOWN\""));
        } finally {
            central.close();
        }
    }

    @Test
    void reportsSpoolCapacityRejectionWithoutCountingPersistenceOrDelivery(
            @TempDir Path tempDirectory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        int udpPort;
        try (DatagramSocket probe = new DatagramSocket(0)) {
            udpPort = probe.getLocalPort();
        }
        NetflowV9Config config = new NetflowV9Config(
                true, "127.0.0.1", udpPort, 1400, 8, 1, 100,
                Duration.ofMinutes(60), "netflow-capacity-test",
                "netflow-capacity-deployment", "https://localhost:1",
                tls.clientKeyStore().toString(), tls.password(),
                tls.trustStore().toString(), tls.password(),
                tempDirectory.resolve("capacity-spool").toString(),
                1, KEY,
                List.of(new ExporterRegistry.ExporterRegistration(
                        "127.0.0.1/32", true)));

        try (NetflowV9UdpListener listener = new NetflowV9UdpListener(config);
             DatagramSocket exporter = new DatagramSocket()) {
            listener.start();
            InetSocketAddress destination =
                    new InetSocketAddress(InetAddress.getByName("127.0.0.1"), udpPort);
            byte[] template = templatePacket();
            exporter.send(new DatagramPacket(template, template.length, destination));
            byte[] data = dataPacket();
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
    void retriesEncryptedStartupBacklogAfterCentralRecovery(
            @TempDir Path tempDirectory) throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        AtomicBoolean available = new AtomicBoolean(false);
        AtomicInteger requests = new AtomicInteger();
        TestHttpsServer central = new TestHttpsServer(tls);
        central.createContext("/", exchange -> {
            requests.incrementAndGet();
            String body = new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            Matcher batch = Pattern.compile("\"batchId\":\"([^\"]+)\"")
                    .matcher(body);
            Matcher checksum = Pattern.compile("\"checksum\":\"([0-9a-fA-F]{64})\"")
                    .matcher(body);
            String batchId = batch.find() ? batch.group(1) : "";
            String checksumValue = checksum.find() ? checksum.group(1) : "";
            int status = available.get() ? 200 : 503;
            byte[] response = ("{\"acceptedCount\":1,\"duplicateCount\":0,"
                    + "\"rejectedCount\":0,\"batchId\":\"" + batchId
                    + "\",\"checksum\":\"" + checksumValue + "\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        central.start();

        String spoolDirectory = tempDirectory.resolve("netflow-spool").toString();
        String batchId = "netflow-v9:queued";
        String checksum = "cd".repeat(32);
        String envelope = "{\"batchId\":\"" + batchId
                + "\",\"checksum\":\"" + checksum
                + "\",\"events\":[{\"eventType\":\"NETFLOW_V9_FLOW\","
                + "\"provenance\":\"UNKNOWN\"}]}";
        EncryptedSpool pending = new EncryptedSpool(
                spoolDirectory, KEY, 4096);
        pending.enqueue(batchId, envelope);

        int udpPort;
        try (DatagramSocket probe = new DatagramSocket(0)) {
            udpPort = probe.getLocalPort();
        }
        NetflowV9Config config = new NetflowV9Config(
                true, "127.0.0.1", udpPort, 1400, 8, 2, 100,
                Duration.ofMinutes(60), "netflow-test", "deployment-test",
                central.baseUrl(), tls.clientKeyStore().toString(),
                tls.password(), tls.trustStore().toString(), tls.password(),
                spoolDirectory, 4096, KEY,
                List.of(new ExporterRegistry.ExporterRegistration(
                        "127.0.0.1/32", true)));

        try (NetflowV9UdpListener listener = new NetflowV9UdpListener(config)) {
            listener.start();
            assertTrue(listener.isRunning());
            assertTrue(listener.spoolBacklogBytes() > 0);
            assertTrue(listener.metrics().deliveryFailures.get() > 0);

            available.set(true);
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(18);
            while (listener.metrics().successfulDeliveries.get() == 0
                    && System.nanoTime() < deadline) {
                Thread.sleep(100);
            }

            assertEquals(1, listener.metrics().successfulDeliveries.get());
            assertEquals(0, listener.spoolBacklogBytes());
            assertTrue(requests.get() >= 2);
        } finally {
            central.close();
        }
    }

    @Test
    void rejectsConfiguredUdpPortOutsideValidRange() {
        assertThrows(IllegalArgumentException.class, () -> new NetflowV9Config(
                false, "127.0.0.1", 65536, 1400, 8, 1, 100,
                Duration.ofMinutes(60), "", "", "", "", "", "", "",
                "spool", 4096, "", List.of()));
    }

    @Test
    void detectsDatagramsLargerThanConfiguredLimit(@TempDir Path tempDirectory)
            throws Exception {
        TlsTestMaterial tls = TlsTestMaterial.shared();
        int udpPort;
        try (DatagramSocket probe = new DatagramSocket(0)) {
            udpPort = probe.getLocalPort();
        }
        NetflowV9Config config = new NetflowV9Config(
                true, "127.0.0.1", udpPort, 20, 8, 1, 100,
                Duration.ofMinutes(60), "netflow-test", "deployment-test",
                "https://localhost:12345", tls.clientKeyStore().toString(),
                tls.password(), tls.trustStore().toString(), tls.password(),
                tempDirectory.resolve("oversized-spool").toString(),
                4096, KEY,
                List.of(new ExporterRegistry.ExporterRegistration(
                        "127.0.0.1/32", true)));

        try (NetflowV9UdpListener listener = new NetflowV9UdpListener(config);
             DatagramSocket exporter = new DatagramSocket()) {
            listener.start();
            byte[] oversized = new byte[21];
            exporter.send(new DatagramPacket(
                    oversized, oversized.length,
                    new InetSocketAddress(InetAddress.getByName("127.0.0.1"), udpPort)));

            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
            while (listener.metrics().oversizedDatagrams.get() == 0
                    && System.nanoTime() < deadline) {
                Thread.sleep(25);
            }
            assertEquals(1, listener.metrics().oversizedDatagrams.get());
            assertEquals(1, listener.metrics().rejectedPackets.get());
        }
    }

    private byte[] templatePacket() {
        java.nio.ByteBuffer buffer = java.nio.ByteBuffer.allocate(52)
                .order(java.nio.ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 9).putShort((short) 1)
                .putInt(1000).putInt(1700000000)
                .putInt(99).putInt(123);
        buffer.putShort((short) 0).putShort((short) 32);
        buffer.putShort((short) 256).putShort((short) 6);
        buffer.putShort((short) 8).putShort((short) 4);
        buffer.putShort((short) 12).putShort((short) 4);
        buffer.putShort((short) 7).putShort((short) 2);
        buffer.putShort((short) 11).putShort((short) 2);
        buffer.putShort((short) 4).putShort((short) 1);
        buffer.putShort((short) 2).putShort((short) 4);
        return buffer.array();
    }

    private byte[] dataPacket() {
        java.nio.ByteBuffer buffer = java.nio.ByteBuffer.allocate(41)
                .order(java.nio.ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 9).putShort((short) 1)
                .putInt(1000).putInt(1700000000)
                .putInt(100).putInt(123);
        buffer.putShort((short) 256).putShort((short) 21);
        buffer.put(new byte[] {(byte) 192, 0, 2, 10});
        buffer.put(new byte[] {(byte) 198, 51, 100, 20});
        buffer.putShort((short) 12345).putShort((short) 443);
        buffer.put((byte) 6).putInt(12);
        return buffer.array();
    }
}
