package com.cybnexis.integration.incident;

import com.cybnexis.integration.CentralApiClient;
import com.cybnexis.integration.CentralApiException;
import com.cybnexis.integration.CentralApiProperties;
import com.cybnexis.model.enums.IncidentStatus;
import com.cybnexis.model.enums.Severity;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class CentralIncidentServiceTest {

    private CentralIncidentServiceTest() {}

    public static void main(String[] args) throws Exception {
        testListAndPagination();
        testDetailAndStatusRequest();
        testCreateRequest();
        testUnauthorized();
        testForbidden();
        testNotFound();
        testMalformedResponse();
        testNetworkFailure();
        System.out.println("Central incident service tests passed.");
    }

    private static void testListAndPagination() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/incidents", exchange -> {
            String query = exchange.getRequestURI().getRawQuery();
            if (query == null || !query.contains("limit=50")
                    || !query.contains("status=OPEN")
                    || !query.contains("before=42")) {
                send(exchange, 400, "{}");
                return;
            }
            if (!"Bearer test-access-token".equals(
                    exchange.getRequestHeaders().getFirst("Authorization"))) {
                send(exchange, 401,
                        "{\"error\":{\"code\":\"UNAUTHORIZED\",\"message\":\"Authentication required.\"}}");
                return;
            }
            send(exchange, 200, """
                    {"items":[
                      {"id":43,"title":"Central","description":"Test","severity":"HIGH",
                       "status":"OPEN","investigatorSubject":"sub-1",
                       "resolutionNotes":null,"createdAt":"2026-11-22T12:00:00Z",
                       "updatedAt":"2026-11-22T12:01:00Z"}
                    ],"nextCursor":43}
                    """);
        });
        server.start();
        try {
            CentralIncidentPage page =
                    service(server).list(IncidentStatus.OPEN, 42L, 50);
            if (page.incidents().size() != 1
                    || page.nextCursor() != 43
                    || page.incidents().get(0).investigatorSubject() == null) {
                throw new AssertionError("Central incident pagination failed.");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testDetailAndStatusRequest() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/incidents/43/status", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            if (!body.contains("\"status\":\"RESOLVED\"")
                    || !body.contains("resolved by analyst")) {
                send(exchange, 400, "{}");
                return;
            }
            send(exchange, 200, """
                    {"id":43,"title":"Central","description":"Test","severity":"HIGH",
                     "status":"RESOLVED","investigatorSubject":"sub-1",
                     "resolutionNotes":"resolved by analyst",
                     "createdAt":"2026-11-22T12:00:00Z",
                     "updatedAt":"2026-11-22T12:30:00Z"}
                    """);
        });
        server.createContext("/api/v1/incidents/43", exchange ->
                send(exchange, 200, """
                        {"id":43,"title":"Central","description":"Test","severity":"HIGH",
                         "status":"INVESTIGATING","investigatorSubject":null,
                         "resolutionNotes":null,"createdAt":"2026-11-22T12:00:00Z",
                         "updatedAt":"2026-11-22T12:10:00Z",
                         "linkedAlertIds":[21,22]}
                        """));
        server.start();
        try {
            CentralIncidentService service = service(server);
            var detail = service.get(43);
            var dto = service.getDto(43);
            if (detail.getId() != 43 || detail.getInvestigatorId() != null
                    || !dto.linkedAlertIds().equals(java.util.List.of(21L, 22L))) {
                throw new AssertionError("Central incident detail mapping failed.");
            }
            var updated = service.updateStatus(
                    43, IncidentStatus.RESOLVED, "resolved by analyst");
            if (updated.getStatus() != IncidentStatus.RESOLVED) {
                throw new AssertionError("Central incident status mapping failed.");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testCreateRequest() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/incidents", exchange -> {
            if (!"POST".equals(exchange.getRequestMethod())) {
                send(exchange, 405, "{}");
                return;
            }
            String body = new String(exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            if (!body.contains("\"title\":\"New \\\"incident\\\"\"")
                    || !body.contains("\"severity\":\"HIGH\"")) {
                send(exchange, 400, "{}");
                return;
            }
            send(exchange, 200, """
                    {"id":44,"title":"New \\"incident\\"","description":"Test",
                     "severity":"HIGH","status":"OPEN","investigatorSubject":"sub-1",
                     "resolutionNotes":null,"createdAt":"2026-11-22T12:00:00Z",
                     "updatedAt":"2026-11-22T12:00:00Z"}
                    """);
        });
        server.start();
        try {
            var incident = service(server).create(
                    "New \"incident\"", "Test", Severity.HIGH);
            if (incident.getId() != 44) {
                throw new AssertionError("Central incident create mapping failed.");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testUnauthorized() throws Exception {
        assertStatus("/unauthorized", 401, "UNAUTHORIZED");
    }

    private static void testForbidden() throws Exception {
        assertStatus("/forbidden", 403, "FORBIDDEN");
    }

    private static void testNotFound() throws Exception {
        assertStatus("/missing", 404, "NOT_FOUND");
    }

    private static void assertStatus(String path, int status, String code)
            throws Exception {
        HttpServer server = server();
        server.createContext(path, exchange -> send(exchange, status,
                "{\"error\":{\"code\":\"" + code
                        + "\",\"message\":\"Safe message.\"}}"));
        server.start();
        try {
            CentralApiClient client =
                    new CentralApiClient(properties(server));
            try {
                client.send("GET", path, null, "test-access-token");
                throw new AssertionError("HTTP " + status + " should fail.");
            } catch (CentralApiException ex) {
                if (!Integer.valueOf(status).equals(ex.getHttpStatus())
                        || !code.equals(ex.getCode())) {
                    throw new AssertionError("HTTP " + status + " mapping failed.");
                }
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testMalformedResponse() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/incidents/45", exchange ->
                send(exchange, 200, "{bad"));
        server.start();
        try {
            try {
                service(server).get(45);
                throw new AssertionError("Malformed incident response should fail.");
            } catch (CentralApiException ex) {
                if (!"MALFORMED_JSON".equals(ex.getCode())) {
                    throw new AssertionError("Malformed response code failed.");
                }
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testNetworkFailure() throws Exception {
        CentralApiProperties properties = CentralApiProperties.of(
                true, "http://127.0.0.1:1",
                Duration.ofMillis(300), Duration.ofSeconds(1),
                Duration.ofSeconds(1), 4096);
        CentralIncidentService service =
                new CentralIncidentService(
                        new CentralApiClient(properties),
                        () -> "test-access-token");
        try {
            service.get(1);
            throw new AssertionError("Connection failure should fail.");
        } catch (CentralApiException ex) {
            if (!"CONNECTION_REFUSED".equals(ex.getCode())
                    && !"NETWORK_FAILURE".equals(ex.getCode())) {
                throw new AssertionError("Network failure code failed.");
            }
        }
    }

    private static CentralIncidentService service(HttpServer server) {
        return new CentralIncidentService(
                new CentralApiClient(properties(server)),
                () -> "test-access-token");
    }

    private static CentralApiProperties properties(HttpServer server) {
        return CentralApiProperties.of(
                true, "http://127.0.0.1:" + server.getAddress().getPort(),
                Duration.ofSeconds(1), Duration.ofSeconds(2),
                Duration.ofSeconds(2), 4096);
    }

    private static HttpServer server() throws Exception {
        return HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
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
