package com.cybnexis.collector.ipfix;

import com.cybnexis.collector.testing.TestHttpsServer;
import com.cybnexis.collector.testing.TlsTestMaterial;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CentralIngestionClientTest {
    private static TlsTestMaterial tls;

    @BeforeAll
    static void createTestTlsMaterial() throws Exception {
        tls = TlsTestMaterial.shared();
    }

    @Test
    void requiresHttpsAndRejectsPlainHttpEvenOnLoopback() {
        assertThrows(IllegalArgumentException.class, () ->
                new CentralIngestionClient(config("http://localhost:8080")));
        assertThrows(IllegalArgumentException.class, () ->
                new CentralIngestionClient(config("http://127.0.0.1:8080")));
        assertThrows(IllegalArgumentException.class, () ->
                new CentralIngestionClient(config("https://user@central.example.test")));
    }

    @Test
    void requiresClientIdentityAndTrustedServerMaterial() {
        assertThrows(IllegalArgumentException.class, () ->
                new CentralIngestionClient(config(
                        "https://central.example.test",
                        tls.trustStore().toString(),
                        tls.trustStore().toString())));
        assertThrows(IllegalArgumentException.class, () ->
                new CentralIngestionClient(config(
                        "https://central.example.test",
                        tls.clientKeyStore().toString(),
                        tls.directory() + "\\missing-truststore.p12")));
        assertThrows(IllegalArgumentException.class, () ->
                new CentralIngestionClient(config(
                        "https://central.example.test",
                        tls.expiredClientKeyStore().toString(),
                        tls.trustStore().toString())));
    }

    @Test
    void requiresAnAcceptedOrDuplicateBatchAcknowledgement() throws Exception {
        var client = new CentralIngestionClient(config("https://localhost:8443"));
        assertTrue(client.acknowledged(
                "{\"acceptedCount\":1,\"duplicateCount\":0,\"rejectedCount\":0}"));
        assertTrue(client.acknowledged(
                "{\"acceptedCount\":0,\"duplicateCount\":1,\"rejectedCount\":0}"));
        assertFalse(client.acknowledged(
                "{\"acceptedCount\":0,\"duplicateCount\":0,\"rejectedCount\":1}"));
        assertFalse(client.acknowledged("{}"));
    }

    @Test
    void requiresAcknowledgementToMatchBatchIdentityAndChecksum() throws Exception {
        var client = new CentralIngestionClient(config("https://localhost:8443"));
        String checksum = "ab".repeat(32);
        assertTrue(client.acknowledged(
                "{\"acceptedCount\":1,\"duplicateCount\":0,\"rejectedCount\":0,"
                        + "\"batchId\":\"ipfix:test\",\"checksum\":\"" + checksum + "\"}",
                "ipfix:test", checksum));
        assertFalse(client.acknowledged(
                "{\"acceptedCount\":1,\"duplicateCount\":0,\"rejectedCount\":0,"
                        + "\"batchId\":\"ipfix:wrong\",\"checksum\":\"" + checksum + "\"}",
                "ipfix:test", checksum));
        assertFalse(client.acknowledged(
                "{\"acceptedCount\":1,\"duplicateCount\":0,\"rejectedCount\":0,"
                        + "\"batchId\":\"ipfix:test\",\"checksum\":\"" + "cd".repeat(32) + "\"}",
                "ipfix:test", checksum));
    }

    @Test
    void sendsOnlyOverTrustedMutualTlsAndChecksServerHostname() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        try (TestHttpsServer server = new TestHttpsServer(tls)) {
            server.createContext("/api/v1/collector/ipfix/batches", exchange -> {
                requests.incrementAndGet();
                String body = new String(
                        exchange.getRequestBody().readAllBytes(),
                        StandardCharsets.UTF_8);
                byte[] response = acknowledgement(body, 200);
                exchange.getResponseHeaders().set(
                        "Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
                exchange.close();
            });
            server.start();

            CentralIngestionClient client =
                    new CentralIngestionClient(config(server.baseUrl()));
            String checksum = "ab".repeat(32);
            String payload = "{\"events\":[],\"batchId\":\"ipfix:test\","
                    + "\"checksum\":\"" + checksum + "\"}";
            CentralIngestionClient.DeliveryResult result =
                    client.deliverWithResult(
                            payload, "ipfix:test", checksum);
            assertEquals(CentralIngestionClient.DeliveryStatus.SUCCESS, result.status());
            assertEquals(1, requests.get());

            CentralIngestionClient wrongHostname =
                    new CentralIngestionClient(config(server.mismatchedHostUrl()));
            CentralIngestionClient.DeliveryResult hostnameResult =
                    wrongHostname.deliverWithResult(
                            payload, "ipfix:test", checksum);
            assertEquals(
                    CentralIngestionClient.DeliveryStatus.RETRYABLE_FAILURE,
                    hostnameResult.status());
            assertEquals(1, requests.get());
        }
    }

    @Test
    void rejectsUntrustedClientCertificateWithoutServerFallback() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        try (TestHttpsServer server = new TestHttpsServer(tls)) {
            server.createContext("/api/v1/collector/ipfix/batches", exchange -> {
                requests.incrementAndGet();
                exchange.sendResponseHeaders(200, -1);
                exchange.close();
            });
            server.start();

            CentralIngestionClient untrusted =
                    new CentralIngestionClient(config(
                            server.baseUrl(),
                            tls.untrustedClientKeyStore().toString(),
                            tls.trustStore().toString()));
            CentralIngestionClient.DeliveryResult result =
                    untrusted.deliverWithResult("{}", "ipfix:test", "ab".repeat(32));
            assertEquals(
                    CentralIngestionClient.DeliveryStatus.RETRYABLE_FAILURE,
                    result.status());
            assertEquals(0, requests.get());
        }
    }

    @Test
    void doesNotFollowRedirectsToPlainHttp() throws Exception {
        AtomicInteger insecureRequests = new AtomicInteger();
        HttpServer plainServer = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        plainServer.createContext("/", exchange -> {
            insecureRequests.incrementAndGet();
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        plainServer.start();
        try (TestHttpsServer secureServer = new TestHttpsServer(tls)) {
            secureServer.createContext(
                    "/api/v1/collector/ipfix/batches", exchange -> {
                        exchange.getResponseHeaders().set(
                                "Location", "http://127.0.0.1:"
                                        + plainServer.getAddress().getPort() + "/");
                        exchange.sendResponseHeaders(307, -1);
                        exchange.close();
                    });
            secureServer.start();

            CentralIngestionClient client =
                    new CentralIngestionClient(config(secureServer.baseUrl()));
            CentralIngestionClient.DeliveryResult result =
                    client.deliverWithResult("{}", "ipfix:test", "ab".repeat(32));

            assertEquals(
                    CentralIngestionClient.DeliveryStatus.PERMANENT_FAILURE,
                    result.status());
            assertEquals(307, result.httpStatus());
            assertEquals(0, insecureRequests.get());
        } finally {
            plainServer.stop(0);
        }
    }

    @Test
    void classifiesTlsDeliveryFailureAndHttpStatusCorrectly() throws Exception {
        AtomicInteger status = new AtomicInteger(503);
        try (TestHttpsServer server = new TestHttpsServer(tls)) {
            server.createContext("/api/v1/collector/ipfix/batches", exchange -> {
                byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status.get(), body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();

            CentralIngestionClient client =
                    new CentralIngestionClient(config(server.baseUrl()));
            CentralIngestionClient.DeliveryResult retryable =
                    client.deliverWithResult(
                            "{\"events\":[]}", "ipfix:test", "ab".repeat(32));
            assertEquals(
                    CentralIngestionClient.DeliveryStatus.RETRYABLE_FAILURE,
                    retryable.status());

            status.set(400);
            CentralIngestionClient.DeliveryResult permanent =
                    client.deliverWithResult(
                            "{\"events\":[]}", "ipfix:test", "ab".repeat(32));
            assertEquals(
                    CentralIngestionClient.DeliveryStatus.PERMANENT_FAILURE,
                    permanent.status());
        }
    }

    private byte[] acknowledgement(String request, int status) throws IOException {
        String batchId = field(request, "batchId");
        String checksum = field(request, "checksum");
        String body = "{\"acceptedCount\":1,\"duplicateCount\":0,"
                + "\"rejectedCount\":0,\"batchId\":\"" + batchId
                + "\",\"checksum\":\"" + checksum + "\"}";
        return body.getBytes(StandardCharsets.UTF_8);
    }

    private String field(String json, String name) {
        var matcher = java.util.regex.Pattern.compile(
                "\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
        if (!matcher.find()) throw new IllegalArgumentException("Missing " + name);
        return matcher.group(1);
    }

    private IpfixCollectorConfig config(String baseUrl) {
        return config(baseUrl, tls.clientKeyStore().toString(),
                tls.trustStore().toString());
    }

    private IpfixCollectorConfig config(
            String baseUrl, String keyStore, String trustStore) {
        return new IpfixCollectorConfig(
                false, "127.0.0.1", 4739, 65535, 10, 1, 100,
                Duration.ofMinutes(60), "test-collector", "test-deployment",
                baseUrl, keyStore, tls.password(), trustStore, tls.password(),
                "spool", 1024, "", List.of());
    }
}
