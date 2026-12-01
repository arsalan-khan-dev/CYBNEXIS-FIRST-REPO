package com.cybnexis.integration.alert;

import com.cybnexis.integration.CentralApiClient;
import com.cybnexis.integration.CentralApiException;
import com.cybnexis.integration.CentralApiProperties;
import com.cybnexis.model.enums.AlertStatus;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class CentralAlertServiceTest {

    private CentralAlertServiceTest() {}

    public static void main(String[] args) throws Exception {
        testListPagination();
        testDetail();
        testStatusUpdate();
        testLinkToIncident();
        testUnauthorized();
        testForbidden();
        testNotFound();
        testMalformedResponse();
        testNetworkFailure();
        System.out.println("Central alert service tests passed.");
    }

    private static void testListPagination() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/alerts", exchange -> {
            String query = exchange.getRequestURI().getRawQuery();
            if (query == null || !query.contains("limit=50")
                    || !query.contains("status=NEW")
                    || !query.contains("before=20")) {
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
                      {"id":21,"detectionId":null,"sourceIp":"203.0.113.10",
                       "title":"Central alert","description":"Test","severity":"HIGH",
                       "status":"NEW","createdAt":"2026-11-22T12:00:00Z",
                       "updatedAt":"2026-11-22T12:00:00Z"}
                    ],"nextCursor":21}
                    """);
        });
        server.start();
        try {
            CentralAlertPage page =
                    service(server).list(AlertStatus.NEW, 20L, 50);
            if (page.alerts().size() != 1
                    || page.nextCursor() != 21
                    || page.alerts().get(0).id() != 21) {
                throw new AssertionError("Central alert pagination failed.");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testDetail() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/alerts/21", exchange ->
                send(exchange, 200, """
                        {"id":21,"detectionId":null,"sourceIp":"203.0.113.10",
                         "title":"Central alert","description":"Test","severity":"HIGH",
                         "status":"ACKNOWLEDGED","createdAt":"2026-11-22T12:00:00Z",
                         "updatedAt":"2026-11-22T12:10:00Z",
                         "eventRecordId":71,"eventId":"event-71",
                         "provenance":"REAL","incidentIds":[43]}
                        """));
        server.start();
        try {
            CentralAlertService alertService = service(server);
            var alert = alertService.get(21);
            var dto = alertService.getDto(21);
            if (alert.getId() != 21
                    || alert.getAssignedTo() != null
                    || alert.getStatus() != AlertStatus.ACKNOWLEDGED
                    || dto.eventRecordId() != 71
                    || !"event-71".equals(dto.eventId())
                    || !"REAL".equals(dto.provenance())
                    || !dto.incidentIds().equals(java.util.List.of(43L))) {
                throw new AssertionError("Central alert detail mapping failed.");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testStatusUpdate() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/alerts/21/status", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            if (!body.contains("\"status\":\"ACKNOWLEDGED\"")) {
                send(exchange, 400, "{}");
                return;
            }
            send(exchange, 200, """
                    {"id":21,"detectionId":null,"sourceIp":"203.0.113.10",
                     "title":"Central alert","description":"Test","severity":"HIGH",
                     "status":"ACKNOWLEDGED","createdAt":"2026-11-22T12:00:00Z",
                     "updatedAt":"2026-11-22T12:10:00Z"}
                    """);
        });
        server.start();
        try {
            var alert = service(server).updateStatus(
                    21, AlertStatus.ACKNOWLEDGED);
            if (alert.getStatus() != AlertStatus.ACKNOWLEDGED) {
                throw new AssertionError("Central alert status mapping failed.");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testLinkToIncident() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/incidents/43/alerts", exchange -> {
            String body = new String(exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);
            if (!body.contains("\"alertId\":21")) {
                send(exchange, 400, "{}");
                return;
            }
            send(exchange, 200, """
                    {"id":43,"title":"Central incident","description":"Test",
                     "severity":"HIGH","status":"OPEN","investigatorSubject":"sub-1",
                     "resolutionNotes":null,"createdAt":"2026-11-22T12:00:00Z",
                     "updatedAt":"2026-11-22T12:10:00Z"}
                    """);
        });
        server.start();
        try {
            var incident = service(server).linkToIncident(43, 21);
            if (incident == null || incident.getId() != 43
                    || incident.getInvestigatorId() != null) {
                throw new AssertionError("Alert-to-incident link mapping failed.");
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
        server.createContext("/api/v1/alerts/21", exchange ->
                send(exchange, 200, "{bad"));
        server.start();
        try {
            try {
                service(server).get(21);
                throw new AssertionError("Malformed alert response should fail.");
            } catch (CentralApiException ex) {
                if (!"MALFORMED_JSON".equals(ex.getCode())) {
                    throw new AssertionError("Malformed alert response code failed.");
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
        CentralAlertService service =
                new CentralAlertService(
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

    private static CentralAlertService service(HttpServer server) {
        return new CentralAlertService(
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
