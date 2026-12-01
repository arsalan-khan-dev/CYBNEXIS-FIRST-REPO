package com.cybnexis.integration.eventaudit;

import com.cybnexis.integration.CentralApiClient;
import com.cybnexis.integration.CentralApiException;
import com.cybnexis.integration.CentralApiProperties;
import com.cybnexis.integration.CentralDomainAdapter;
import com.cybnexis.integration.audit.CentralAuditService;
import com.cybnexis.integration.dto.CentralProvenance;
import com.cybnexis.integration.event.CentralEventService;
import com.cybnexis.integration.json.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class CentralEventAuditServiceTest {

    private CentralEventAuditServiceTest() {}

    public static void main(String[] args) throws Exception {
        testEventListPagination();
        testEventDetailAndProvenance();
        testAuditPaginationAndOpaqueIdentity();
        testUnauthorized();
        testForbidden();
        testNotFound();
        testMalformedJson();
        testNetworkFailure();
        System.out.println("Central event and audit service tests passed.");
    }

    private static void testEventListPagination() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/events", exchange -> {
            String query = exchange.getRequestURI().getRawQuery();
            if (query == null || !query.contains("limit=50")
                    || !query.contains("before=42")) {
                send(exchange, 400, "{}");
                return;
            }
            send(exchange, 200, """
                    {"items":[
                      {"id":43,"deploymentId":"local-dev","eventId":"event-43",
                       "sourceKind":"NETWORK_FLOW","eventType":"FAILED_LOGIN",
                       "sourceAddress":"203.0.113.10","destinationAddress":"10.0.0.5",
                       "sourcePort":49152,"destinationPort":22,"protocol":"TCP",
                       "packetCount":1,"byteCount":128,
                       "occurredAt":"2026-11-22T12:00:00Z",
                       "receivedAt":"2026-11-22T12:00:01Z",
                       "normalizedAt":"2026-11-22T12:00:02Z",
                       "status":"PROCESSED","simulationOrigin":null,
                       "correlationId":"corr-event"}
                    ],"nextCursor":43}
                    """);
        });
        server.start();
        try {
            var page = eventService(server).list(42L, 50);
            if (page.events().size() != 1
                    || page.nextCursor() != 43
                    || page.events().get(0).simulationOrigin() != null) {
                throw new AssertionError("Central event pagination failed.");
            }
            var mapped = CentralDomainAdapter.toCentralNetworkEvent(
                    page.events().get(0));
            if (mapped == null
                    || mapped.provenance() != CentralProvenance.UNKNOWN
                    || !"corr-event".equals(mapped.correlationId())) {
                throw new AssertionError("Central event provenance mapping failed.");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testEventDetailAndProvenance() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/events/44", exchange ->
                send(exchange, 200, """
                        {"id":44,"deploymentId":"local-dev","eventId":"event-44",
                         "sourceKind":"NETWORK_FLOW","eventType":"PORT_SCAN",
                         "sourceAddress":"203.0.113.11","destinationAddress":"10.0.0.5",
                         "sourcePort":49153,"destinationPort":443,"protocol":"TCP",
                         "packetCount":2,"byteCount":256,
                         "occurredAt":"2026-11-22T12:10:00Z",
                         "receivedAt":"2026-11-22T12:10:01Z",
                         "normalizedAt":"2026-11-22T12:10:02Z",
                         "status":"PROCESSED","simulationOrigin":false,
                         "correlationId":"corr-real"}
                        """));
        server.start();
        try {
            var dto = eventService(server).get(44);
            var mapped = CentralDomainAdapter.toCentralNetworkEvent(dto);
            if (mapped == null
                    || mapped.provenance() != CentralProvenance.UNKNOWN
                    || !mapped.legacyView().getSourceIp().equals("203.0.113.11")) {
                throw new AssertionError("Central event detail/provenance mapping failed.");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testAuditPaginationAndOpaqueIdentity() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/audit-events", exchange -> {
            String query = exchange.getRequestURI().getRawQuery();
            if (query == null || !query.contains("limit=50")
                    || !query.contains("before=20")) {
                send(exchange, 400, "{}");
                return;
            }
            send(exchange, 200, """
                    {"items":[
                      {"id":21,"deploymentId":"local-dev","actorSubject":"opaque-sub",
                       "actorName":"Analyst Name","action":"INCIDENT_CREATED",
                       "targetType":"INCIDENT","targetId":"43","detail":"Created",
                       "correlationId":"corr-audit",
                       "occurredAt":"2026-11-22T12:20:00Z"}
                    ],"nextCursor":21}
                    """);
        });
        server.start();
        try {
            var page = auditService(server).list(20L, 50);
            if (page.records().size() != 1
                    || page.nextCursor() != 21
                    || !"opaque-sub".equals(page.records().get(0).actorSubject())) {
                throw new AssertionError("Audit pagination/opaque subject failed.");
            }
            var audit = CentralDomainAdapter.toLegacyAudit(
                    page.records().get(0));
            if (audit == null
                    || audit.getUserId() != null
                    || !"Analyst Name".equals(audit.getUsername())) {
                throw new AssertionError("Audit legacy mapping fabricated identity.");
            }
        } finally {
            server.stop(0);
        }
    }

    private static void testUnauthorized() throws Exception {
        assertStatus("/events-401", 401, "UNAUTHORIZED");
    }

    private static void testForbidden() throws Exception {
        assertStatus("/audit-403", 403, "FORBIDDEN");
    }

    private static void testNotFound() throws Exception {
        assertStatus("/event-404", 404, "NOT_FOUND");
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

    private static void testMalformedJson() throws Exception {
        HttpServer server = server();
        server.createContext("/api/v1/events/45", exchange ->
                send(exchange, 200, "{bad"));
        server.start();
        try {
            try {
                eventService(server).get(45);
                throw new AssertionError("Malformed event JSON should fail.");
            } catch (CentralApiException ex) {
                if (!"MALFORMED_JSON".equals(ex.getCode())) {
                    throw new AssertionError("Malformed event code failed.");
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
        CentralEventService eventService =
                new CentralEventService(
                        new CentralApiClient(properties),
                        () -> "test-access-token");
        try {
            eventService.get(1);
            throw new AssertionError("Network failure should fail.");
        } catch (CentralApiException ex) {
            if (!"CONNECTION_REFUSED".equals(ex.getCode())
                    && !"NETWORK_FAILURE".equals(ex.getCode())) {
                throw new AssertionError("Network failure code failed.");
            }
        }
    }

    private static CentralEventService eventService(HttpServer server) {
        return new CentralEventService(
                new CentralApiClient(properties(server)),
                () -> "test-access-token");
    }

    private static CentralAuditService auditService(HttpServer server) {
        return new CentralAuditService(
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
