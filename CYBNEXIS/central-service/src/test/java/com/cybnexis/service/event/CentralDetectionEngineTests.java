package com.cybnexis.service.event;

import com.cybnexis.service.config.CybnexisProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.profiles.active=test",
        "server.port=0",
        "cybnexis.detection.brute-force.threshold=5",
        "cybnexis.detection.brute-force.window-seconds=60",
        "cybnexis.detection.brute-force.cooldown-seconds=60",
        "cybnexis.detection.port-scan.threshold=15",
        "cybnexis.detection.port-scan.window-seconds=30",
        "cybnexis.detection.port-scan.cooldown-seconds=60",
        "cybnexis.detection.ddos.single-threshold=20",
        "cybnexis.detection.ddos.global-threshold=45",
        "cybnexis.detection.ddos.window-seconds=10",
        "cybnexis.detection.ddos.cooldown-seconds=60",
        "cybnexis.detection.sql-injection.cooldown-seconds=60",
        "cybnexis.detection.access-policy.cooldown-seconds=60"
})
@AutoConfigureMockMvc
class CentralDetectionEngineTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final SqlInjectionSignatureAnalyzer sqliAnalyzer =
            new SqlInjectionSignatureAnalyzer();
    private final AccessPolicyEvaluator accessPolicyEvaluator =
            new AccessPolicyEvaluator();

    @BeforeEach
    void clearTables() {
        jdbcTemplate.update("DELETE FROM central_incident_alert_links");
        jdbcTemplate.update("DELETE FROM central_incidents");
        jdbcTemplate.update("DELETE FROM central_alerts");
        jdbcTemplate.update("DELETE FROM central_detection_results");
        jdbcTemplate.update("DELETE FROM central_event_processing");
        jdbcTemplate.update("DELETE FROM central_events");
    }

    @Test
    void sqlInjectionAnalyzerHandlesEvasionAndRedactsPayloads() {
        List<String> basic = sqliAnalyzer.matchSignatures(
                "GET /login?user=admin&password=SecretValue123' OR 1=1 UNION SELECT * FROM users--");
        assertThat(basic).contains("union select", "or 1=1", "--");
        String sig = sqliAnalyzer.redactedSignature(basic);
        assertThat(sig).startsWith("SQLI_SIGNATURES[");
        assertThat(sig).doesNotContain("SecretValue123").doesNotContain("admin");

        List<String> encodedAndComments = sqliAnalyzer.matchSignatures(
                "GET /search?q=%27%20UnIoN/**/SeLeCt%00%20id%20from%20users%20--");
        assertThat(encodedAndComments).contains("union select", "union", "select");

        List<String> doubleEncoded = sqliAnalyzer.matchSignatures(
                "GET /item?id=%2527%2520OR%25201%253D1--");
        assertThat(doubleEncoded).contains("or 1=1", "1=1", "--");

        List<String> malformedPercent = sqliAnalyzer.matchSignatures(
                "GET /item?id=1%ZZ UNION SELECT 1,2--");
        assertThat(malformedPercent).contains("union select", "union", "select", "--");

        assertThat(sqliAnalyzer.matchSignatures(
                "GET /products?category=selection&status=unionized&mode=update")).isEmpty();
    }

    @Test
    void accessPolicyEvaluatorValidatesCidrsProtocolsAndFailsClosed() {
        CybnexisProperties.AccessPolicy policy = new CybnexisProperties.AccessPolicy();

        CentralEvent externalMysql = flowEvent(
                "ap-1", "CONNECTION", "203.0.113.50", "10.0.0.5", 3306, "TCP", Instant.now());
        Optional<RuleDetection> extHit = accessPolicyEvaluator.evaluate(externalMysql, policy, "203.0.113.50");
        assertThat(extHit).isPresent();
        assertThat(extHit.get().severity()).isEqualTo("HIGH");
        assertThat(extHit.get().matchedSignature()).isEqualTo("RESTRICTED_PORT=3306");

        CentralEvent malformedIp = flowEvent(
                "ap-2", "CONNECTION", "192.168.18.999", "10.0.0.5", 3306, "TCP", Instant.now());
        assertThat(accessPolicyEvaluator.evaluate(malformedIp, policy, "malformed")).isPresent();

        CentralEvent trustedMysql = flowEvent(
                "ap-3", "CONNECTION", "192.168.18.19", "10.0.0.5", 3306, "TCP", Instant.now());
        assertThat(accessPolicyEvaluator.evaluate(trustedMysql, policy, "192.168.18.19")).isEmpty();

        CentralEvent protoViolation = flowEvent(
                "ap-4", "CONNECTION", "192.168.18.19", "10.0.0.5", 443, "HTTP", Instant.now());
        Optional<RuleDetection> protoHit = accessPolicyEvaluator.evaluate(protoViolation, policy, "192.168.18.19");
        assertThat(protoHit).isPresent();
        assertThat(protoHit.get().matchedSignature()).isEqualTo("PROTOCOL_VIOLATION=443:HTTP");

        assertThat(accessPolicyEvaluator.isTrustedAddress(
                "fd00::10", List.of("fd00::/8"))).isTrue();
        assertThat(accessPolicyEvaluator.isTrustedAddress(
                "fd00::10", List.of("fd00::/129", "host.example"))).isFalse();
    }

    @Test
    void bruteForceRespectsThresholdWindowAndCooldownAndAllowsPostCooldownRecovery() throws Exception {
        Instant base = Instant.parse("2026-12-01T10:00:00Z");

        submitBatch(buildFailedLoginBatch("bf-under", "203.0.113.10", 4, base));
        awaitAllProcessed(4);
        assertThat(alertCount("FAILED_LOGIN", "203.0.113.10")).isZero();

        submitBatch(buildFailedLoginBatch("bf-cross", "203.0.113.10", 1, base.plusSeconds(5)));
        awaitAllProcessed(5);
        assertThat(alertCount("FAILED_LOGIN", "203.0.113.10")).isEqualTo(1);

        submitBatch(buildFailedLoginBatch("bf-cool", "203.0.113.10", 3, base.plusSeconds(10)));
        awaitAllProcessed(8);
        assertThat(alertCount("FAILED_LOGIN", "203.0.113.10")).isEqualTo(1);

        submitBatch(buildFailedLoginBatch("bf-after", "203.0.113.10", 5, base.plusSeconds(80)));
        awaitAllProcessed(13);
        assertThat(alertCount("FAILED_LOGIN", "203.0.113.10")).isEqualTo(2);

        submitBatch(List.of(eventJson(
                "bf-neg-ok", "LOGIN_SUCCESS", "NETWORK_FLOW", "203.0.113.11",
                "10.0.0.5", 49100, 22, "TCP", "ok", base.plusSeconds(90))));
        awaitAllProcessed(14);
        assertThat(alertCount("FAILED_LOGIN", "203.0.113.11")).isZero();
    }

    @Test
    void portScanCorrelatesDistinctTcpPortsWithinWindow() throws Exception {
        Instant base = Instant.parse("2026-12-01T11:00:00Z");
        StringBuilder first14 = new StringBuilder();
        for (int p = 1; p <= 14; p++) {
            if (p > 1) first14.append(',');
            first14.append(eventJson("ps-14-" + p, "CONNECTION", "NETWORK_FLOW",
                    "198.51.100.20", "10.0.0.5", 50000, 2000 + p, "TCP", "syn", base.plusSeconds(p)));
        }
        submitRawBatch(first14.toString());
        awaitAllProcessed(14);
        assertThat(alertCount("PORT_PROBE", "198.51.100.20")).isZero();

        submitBatch(List.of(
                eventJson("ps-15", "CONNECTION", "NETWORK_FLOW",
                        "198.51.100.20", "10.0.0.5", 50000, 2015, "TCP", "syn", base.plusSeconds(15)),
                eventJson("ps-16-cool", "CONNECTION", "NETWORK_FLOW",
                        "198.51.100.20", "10.0.0.5", 50000, 2016, "TCP", "syn", base.plusSeconds(16))));
        awaitAllProcessed(16);
        assertThat(alertCount("PORT_PROBE", "198.51.100.20")).isEqualTo(1);
    }

    @Test
    void ddosCorrelatesSingleSourceAndGlobalConcurrentVolumetricFloods() throws Exception {
        Instant base = Instant.parse("2026-12-01T12:00:00Z");

        StringBuilder singleSource = new StringBuilder();
        for (int i = 1; i <= 25; i++) {
            if (i > 1) singleSource.append(',');
            singleSource.append(eventJson("ddos-src-" + i, "HTTP_REQUEST", "NETWORK_FLOW",
                    "198.51.100.30", "10.0.0.5", 51000 + i, 443, "HTTPS",
                    "GET /health", base.plusMillis(i * 100L)));
        }
        submitRawBatch(singleSource.toString());
        awaitAllProcessed(25);
        assertThat(alertCount("HTTP_FLOOD", "198.51.100.30")).isEqualTo(1);

        StringBuilder distributed = new StringBuilder();
        for (int i = 1; i <= 50; i++) {
            if (i > 1) distributed.append(',');
            distributed.append(eventJson("ddos-dist-" + i, "HTTP_REQUEST", "NETWORK_FLOW",
                    "198.51.101." + i, "10.0.0.5", 52000 + i, 443, "HTTPS",
                    "GET /index.html", base.plusSeconds(120).plusMillis(i * 50L)));
        }
        submitRawBatch(distributed.toString());
        awaitAllProcessed(75);
        Integer globalAlerts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM central_detection_results WHERE matched_signature LIKE 'GLOBAL_RATE=%'",
                Integer.class);
        assertThat(globalAlerts).isEqualTo(1);
    }

    @Test
    void unrelatedNetworkFlowsDoNotContributeToHttpFloodThresholds() throws Exception {
        Instant base = Instant.parse("2026-12-01T12:30:00Z");
        StringBuilder unrelatedFlows = new StringBuilder();
        for (int i = 1; i <= 20; i++) {
            if (i > 1) unrelatedFlows.append(',');
            unrelatedFlows.append(eventJson("non-http-source-" + i, "CONNECTION", "NETWORK_FLOW",
                    "198.51.100.77", "10.0.0.5", 54000 + i, 2222, "TCP",
                    "connection", base.plusMillis(i * 10L)));
        }
        for (int i = 1; i <= 45; i++) {
            unrelatedFlows.append(',');
            unrelatedFlows.append(eventJson("non-http-global-" + i, "CONNECTION", "NETWORK_FLOW",
                    "198.51.101." + i, "10.0.0.5", 55000 + i, 2222, "TCP",
                    "connection", base.plusMillis((20 + i) * 10L)));
        }

        submitRawBatch(unrelatedFlows.toString());
        awaitAllProcessed(65);

        assertThat(alertCount("HTTP_FLOOD", "198.51.100.77")).isZero();
        Integer globalAlerts = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM central_detection_results "
                        + "WHERE rule_code='HTTP_FLOOD' AND matched_signature LIKE 'GLOBAL_RATE=%'",
                Integer.class);
        assertThat(globalAlerts).isZero();
    }

    @Test
    void accessPolicyCooldownSuppressesDuplicatesAndRecoversAfterWindow() throws Exception {
        Instant base = Instant.parse("2026-12-01T12:45:00Z");
        submitBatch(List.of(eventJson("ap-cool-1", "CONNECTION", "NETWORK_FLOW",
                "203.0.113.60", "10.0.0.5", 54001, 3306, "TCP", "connection", base)));
        awaitAllProcessed(1);
        submitBatch(List.of(eventJson("ap-cool-2", "CONNECTION", "NETWORK_FLOW",
                "203.0.113.60", "10.0.0.5", 54002, 3306, "TCP", "connection",
                base.plusSeconds(5))));
        awaitAllProcessed(2);
        submitBatch(List.of(eventJson("ap-cool-3", "CONNECTION", "NETWORK_FLOW",
                "203.0.113.60", "10.0.0.5", 54003, 3306, "TCP", "connection",
                base.plusSeconds(70))));
        awaitAllProcessed(3);

        assertThat(alertCount("ACCESS_POLICY", "203.0.113.60")).isEqualTo(2);
    }

    @Test
    void sqlInjectionAndAccessPolicyPersistUnknownProvenanceWithoutLeakingPayloads() throws Exception {
        Instant now = Instant.parse("2026-12-01T13:00:00Z");
        submitBatch(List.of(
                eventJson("sqli-1", "HTTP_REQUEST", "NETWORK_FLOW", "203.0.113.40",
                        "10.0.0.5", 53001, 443, "HTTPS",
                        "GET /login?user=admin&password=TopSecretPassword99' UNION SELECT * FROM users--",
                        now),
                eventJson("sqli-2-cool", "HTTP_REQUEST", "NETWORK_FLOW", "203.0.113.40",
                        "10.0.0.5", 53002, 443, "HTTPS",
                        "GET /search?q=1' OR 1=1--", now.plusSeconds(5)),
                eventJson("sqli-neg", "HTTP_REQUEST", "NETWORK_FLOW", "203.0.113.41",
                        "10.0.0.5", 53003, 443, "HTTPS",
                        "GET /catalog?filter=selection&group=unionized", now.plusSeconds(6)),
                eventJson("ap-ext-db", "CONNECTION", "NETWORK_FLOW", "203.0.113.50",
                        "10.0.0.5", 53004, 3306, "TCP",
                        "External DB connection", now.plusSeconds(7)),
                eventJson("ap-lan-db-neg", "CONNECTION", "NETWORK_FLOW", "192.168.18.19",
                        "10.0.0.5", 53005, 3306, "TCP",
                        "Internal DB connection", now.plusSeconds(8))));
        awaitAllProcessed(5);

        assertThat(alertCount("SQL_INJECTION", "203.0.113.40")).isEqualTo(1);
        assertThat(alertCount("SQL_INJECTION", "203.0.113.41")).isZero();
        assertThat(alertCount("ACCESS_POLICY", "203.0.113.50")).isEqualTo(1);
        assertThat(alertCount("ACCESS_POLICY", "192.168.18.19")).isZero();

        String sqliDesc = jdbcTemplate.queryForObject(
                "SELECT a.description FROM central_alerts a WHERE a.source_ip='203.0.113.40'",
                String.class);
        assertThat(sqliDesc).doesNotContain("TopSecretPassword99");

        Integer unknownCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM central_events WHERE provenance='UNKNOWN' AND simulation_origin=FALSE",
                Integer.class);
        assertThat(unknownCount).isEqualTo(5);
    }

    private List<String> buildFailedLoginBatch(
            String prefix, String srcIp, int count, Instant start) {
        java.util.ArrayList<String> list = new java.util.ArrayList<>();
        for (int i = 1; i <= count; i++) {
            list.add(eventJson(prefix + "-" + i + "-" + UUID.randomUUID().toString().substring(0, 6),
                    "FAILED_LOGIN", "NETWORK_FLOW", srcIp, "10.0.0.5",
                    49000 + i, 22, "TCP", "Failed password attempt", start.plusMillis(i * 100L)));
        }
        return list;
    }

    private void submitBatch(List<String> items) throws Exception {
        submitRawBatch(String.join(",", items));
    }

    private void submitRawBatch(String itemsJson) throws Exception {
        mockMvc.perform(post("/api/v1/events")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("{\"events\":[" + itemsJson + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectedCount").value(0));
    }

    private void awaitAllProcessed(int expectedTotal) {
        await().untilAsserted(() -> {
            Integer processed = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM central_event_processing WHERE status='PROCESSED'",
                    Integer.class);
            assertThat(processed).isEqualTo(expectedTotal);
        });
    }

    private int alertCount(String ruleCode, String sourceIp) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM central_alerts a "
                        + "JOIN central_detection_results d ON d.id = a.detection_id "
                        + "WHERE d.rule_code=? AND a.source_ip=?",
                Integer.class, ruleCode, sourceIp);
        return count == null ? 0 : count;
    }

    private static String eventJson(String id, String type, String kind,
                                    String src, String dst, int sport, int dport,
                                    String proto, String msg, Instant occurredAt) {
        String safeMsg = msg.replace("\\", "\\\\").replace("\"", "\\\"");
        return """
                {"eventId":"%s","schemaVersion":"1","sourceKind":"%s",
                 "eventType":"%s","sourceAddress":"%s","destinationAddress":"%s",
                 "sourcePort":%d,"destinationPort":%d,"protocol":"%s",
                 "packetCount":1,"byteCount":128,"message":"%s",
                 "occurredAt":"%s","provenance":"UNKNOWN"}
                """.formatted(id, kind, type, src, dst, sport, dport, proto, safeMsg, occurredAt);
    }

    private static CentralEvent flowEvent(String eventId, String eventType, String src,
                                          String dst, Integer dport, String proto, Instant at) {
        return new CentralEvent(
                1L, "local-dev", eventId, EventSourceKind.NETWORK_FLOW, eventType,
                src, dst, 50000, dport, proto, 1L, 64L,
                at, at, at, "PROCESSING", false, null, "UNKNOWN",
                null, null, null, null, at, null, null, null);
    }
}
