package com.cybnexis.integration;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import javax.swing.SwingUtilities;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class CentralApiClientTest {

    private static final Map<HttpServer, ExecutorService> SERVER_EXECUTORS =
            new java.util.IdentityHashMap<>();

    private CentralApiClientTest() {}

    public static void main(String[] args) throws Exception {
        testDisabledByDefault();
        testBaseUrlConfiguration();
        testSuccessfulResponseAndCorrelationHeader();
        testRedirectingHttpClientRejected();
        testBearerTokenAttachment();
        testNonSuccessStatus();
        testResponseSizeLimit();
        testMalformedJson();
        testConnectionFailure();
        testTimeout();
        testSensitiveHeaderRedaction();
        testSwingWorkerCallbackRunsOnEdt();
        System.out.println("Desktop central API client tests passed (12 cases).");
    }

    private static void testDisabledByDefault() throws Exception {
        CentralApiProperties properties = CentralApiProperties.load();
        if (properties.isEnabled()) throw new AssertionError("Central mode must be opt-in.");
    }

    private static void testBaseUrlConfiguration() throws Exception {
        CentralApiProperties properties = CentralApiProperties.of(
                true, "http://127.0.0.1:8080", Duration.ofSeconds(1),
                Duration.ofSeconds(2), Duration.ofSeconds(2), 1024);
        if (!properties.isEnabled()
                || !"127.0.0.1".equals(properties.getBaseUri().getHost())) {
            throw new AssertionError("Base URL configuration failed.");
        }
    }

    private static void testSuccessfulResponseAndCorrelationHeader() throws Exception {
        HttpServer server = server();
        AtomicReference<String> correlationId = new AtomicReference<>();
        server.createContext("/health", exchange -> {
            correlationId.set(exchange.getRequestHeaders()
                    .getFirst("X-Correlation-ID"));
            if (correlationId.get() == null || correlationId.get().isBlank()) {
                send(exchange, 400, "{}");
                return;
            }
            send(exchange, 200, "{\"status\":\"UP\"}");
        });
        server.start();
        try {
            CentralApiProperties properties = CentralApiProperties.of(
                    true, "http://127.0.0.1:" + server.getAddress().getPort(),
                    Duration.ofSeconds(1), Duration.ofSeconds(2),
                    Duration.ofSeconds(2), 4096);
            var response = new CentralApiClient(properties).getJsonObject("/health");
            if (!"UP".equals(response.getString("status"))) {
                throw new AssertionError("Health JSON was not parsed.");
            }
            if (correlationId.get() == null || correlationId.get().isBlank()) {
                throw new AssertionError("Correlation ID was not attached.");
            }
        } finally {
            stopServer(server);
        }
    }

    private static void testNonSuccessStatus() throws Exception {
        HttpServer server = server();
        server.createContext("/denied", exchange ->
                send(exchange, 403,
                        "{\"error\":{\"code\":\"FORBIDDEN\",\"message\":\"Access denied.\"}}"));
        server.start();
        try {
            CentralApiClient client = client(server, 4096);
            try {
                client.get("/denied");
                throw new AssertionError("403 status should raise CentralApiException.");
            } catch (CentralApiException ex) {
                if (!Integer.valueOf(403).equals(ex.getHttpStatus())
                        || !"FORBIDDEN".equals(ex.getCode())) {
                    throw new AssertionError("403 status was not decoded.");
                }
            }
        } finally {
            stopServer(server);
        }
    }

    private static void testBearerTokenAttachment() throws Exception {
        HttpServer server = server();
        AtomicReference<String> authorization = new AtomicReference<>();
        server.createContext("/api/v1/events", exchange -> {
            authorization.set(exchange.getRequestHeaders()
                    .getFirst("Authorization"));
            send(exchange, 200, "{\"items\":[]}");
        });
        server.start();
        try {
            client(server, 4096).send(
                    "GET", "/api/v1/events", null, "synthetic-test-access-token");
            if (!"Bearer synthetic-test-access-token".equals(authorization.get())) {
                throw new AssertionError(
                        "Central API request did not attach its access token as Bearer.");
            }
        } finally {
            stopServer(server);
        }
    }

    private static void testRedirectingHttpClientRejected() {
        CentralApiProperties properties = CentralApiProperties.of(
                true, "https://central.example.test",
                Duration.ofSeconds(1), Duration.ofSeconds(2),
                Duration.ofSeconds(2), 4096);
        HttpClient redirectingClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        try {
            new CentralApiClient(properties, redirectingClient);
            throw new AssertionError(
                    "Central API client accepted an HTTP client that follows redirects.");
        } catch (IllegalArgumentException expected) {
            if (!expected.getMessage().contains("must not follow redirects")) {
                throw new AssertionError("Unexpected redirect policy validation error.");
            }
        }
    }

    private static void testMalformedJson() throws Exception {
        HttpServer server = server();
        server.createContext("/malformed", exchange -> send(exchange, 200, "{bad"));
        server.start();
        try {
            CentralApiClient client = client(server, 4096);
            try {
                client.getJsonObject("/malformed");
                throw new AssertionError("Malformed JSON should fail.");
            } catch (CentralApiException ex) {
                if (!"MALFORMED_JSON".equals(ex.getCode())) {
                    throw new AssertionError("Malformed JSON code was not returned.");
                }
            }
        } finally {
            stopServer(server);
        }
    }

    private static void testResponseSizeLimit() throws Exception {
        HttpServer server = server();
        server.createContext("/large", exchange ->
                send(exchange, 200, "x".repeat(1025)));
        server.start();
        try {
            CentralApiProperties properties = CentralApiProperties.of(
                    true, "http://127.0.0.1:" + server.getAddress().getPort(),
                    Duration.ofSeconds(1), Duration.ofSeconds(2),
                    Duration.ofSeconds(2), 1024);
            try {
                new CentralApiClient(properties).get("/large");
                throw new AssertionError("Oversized response should fail.");
            } catch (CentralApiException ex) {
                if (!"RESPONSE_TOO_LARGE".equals(ex.getCode())) {
                    throw new AssertionError("Response size limit was not enforced.");
                }
            }
        } finally {
            stopServer(server);
        }
    }

    private static void testConnectionFailure() throws Exception {
        CentralApiProperties properties = CentralApiProperties.of(
                true, "http://127.0.0.1:1", Duration.ofMillis(300),
                Duration.ofSeconds(1), Duration.ofSeconds(1), 4096);
        CentralApiClient client = new CentralApiClient(properties);
        try {
            client.get("/health");
            throw new AssertionError("Connection refusal should fail.");
        } catch (CentralApiException ex) {
            if (!"CONNECTION_REFUSED".equals(ex.getCode())
                    && !"NETWORK_FAILURE".equals(ex.getCode())) {
                throw new AssertionError("Unexpected connection failure code: " + ex.getCode());
            }
        }
    }

    private static void testTimeout() throws Exception {
        HttpServer server = server();
        server.createContext("/slow", exchange -> {
            try {
                Thread.sleep(1500);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            send(exchange, 200, "{\"status\":\"UP\"}");
        });
        server.start();
        try {
            CentralApiProperties properties = CentralApiProperties.of(
                    true, "http://127.0.0.1:" + server.getAddress().getPort(),
                    Duration.ofMillis(300), Duration.ofMillis(300),
                    Duration.ofMillis(300), 4096);
            try {
                new CentralApiClient(properties).get("/slow");
                throw new AssertionError("Timeout should fail.");
            } catch (CentralApiException ex) {
                if (!"REQUEST_TIMEOUT".equals(ex.getCode())) {
                    throw new AssertionError("Timeout code was not returned.");
                }
            }
        } finally {
            stopServer(server);
        }
    }

    private static void testSensitiveHeaderRedaction() {
        Map<String, String> redacted = SensitiveDataRedactor.redactHeaders(Map.of(
                "Authorization", "Bearer secret",
                "X-Correlation-ID", "test-id"));
        if (!"[REDACTED]".equals(redacted.get("Authorization"))
                || !"test-id".equals(redacted.get("X-Correlation-ID"))) {
            throw new AssertionError("Sensitive headers were not redacted.");
        }
    }

    private static void testSwingWorkerCallbackRunsOnEdt() throws Exception {
        SwingUtilities.invokeAndWait(() -> {});
        CountDownLatch latch = new CountDownLatch(1);
        AtomicBoolean edt = new AtomicBoolean();
        AtomicReference<Throwable> taskFailure = new AtomicReference<>();
        CentralSwingTask.execute(() -> 42,
                value -> {
                    edt.set(SwingUtilities.isEventDispatchThread());
                    latch.countDown();
                }, failure -> {
                    taskFailure.set(failure);
                    latch.countDown();
                });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("SwingWorker callback did not finish.");
        }
        if (taskFailure.get() != null) {
            throw new AssertionError("SwingWorker background work failed.",
                    taskFailure.get());
        }
        if (!edt.get()) throw new AssertionError("Success callback was not on EDT.");
    }

    private static CentralApiClient client(HttpServer server, int maxBytes) {
        CentralApiProperties properties = CentralApiProperties.of(
                true, "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofSeconds(1), Duration.ofSeconds(2),
                Duration.ofSeconds(2), maxBytes);
        return new CentralApiClient(properties);
    }

    private static HttpServer server() throws Exception {
        HttpServer server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        ExecutorService executor = Executors.newSingleThreadExecutor();
        server.setExecutor(executor);
        SERVER_EXECUTORS.put(server, executor);
        return server;
    }

    private static void stopServer(HttpServer server) throws InterruptedException {
        server.stop(0);
        ExecutorService executor = SERVER_EXECUTORS.remove(server);
        if (executor != null) {
            executor.shutdownNow();
            if (!executor.awaitTermination(2, TimeUnit.SECONDS)) {
                throw new AssertionError("HTTP server executor did not stop.");
            }
        }
    }

    private static void send(HttpExchange exchange, int status, String body) {
        try {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }
}
