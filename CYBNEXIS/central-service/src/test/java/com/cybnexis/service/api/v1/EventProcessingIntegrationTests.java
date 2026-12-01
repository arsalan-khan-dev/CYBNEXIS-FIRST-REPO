package com.cybnexis.service.api.v1;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.profiles.active=test", "server.port=0"})
@AutoConfigureMockMvc
class EventProcessingIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @SpyBean
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clearEvents() {
        jdbcTemplate.update("DELETE FROM central_incident_alert_links");
        jdbcTemplate.update("DELETE FROM central_alerts");
        jdbcTemplate.update("DELETE FROM central_detection_results");
        jdbcTemplate.update("DELETE FROM central_event_processing");
        jdbcTemplate.update("DELETE FROM central_events");
    }

    @Test
    void networkFlowIsAcceptedDurablyAndDuplicateIsIdempotent() throws Exception {
        String body = """
                {"events":[
                  {"eventId":"flow-1","schemaVersion":"1","sourceKind":"NETWORK_FLOW",
                   "eventType":"FAILED_LOGIN","sourceAddress":"203.0.113.10",
                   "destinationAddress":"10.0.0.5","sourcePort":49152,
                   "destinationPort":22,"protocol":"TCP","packetCount":1,
                   "byteCount":128,                   "occurredAt":"2026-11-21T10:00:00Z",
                   "exporterIdentity":"edge-1"}
                ]}
                """;

        mockMvc.perform(post("/api/v1/events")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .header("X-Correlation-ID", "event-test-1")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(1))
                .andExpect(jsonPath("$.duplicateCount").value(0))
                .andExpect(jsonPath("$.rejectedCount").value(0));

        mockMvc.perform(post("/api/v1/events")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .header("X-Correlation-ID", "event-test-2")
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicateCount").value(1))
                .andExpect(jsonPath("$.acceptedCount").value(0));

        awaitProcessingStatus("flow-1", "PROCESSED");
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_events",
                        Integer.class))
                .isEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_detection_results d "
                                + "JOIN central_events e ON e.id=d.event_id "
                                + "WHERE e.event_id='flow-1'",
                        Integer.class))
                .isEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_alerts a "
                                + "JOIN central_detection_results d "
                                + "ON d.id=a.detection_id "
                                + "JOIN central_events e ON e.id=d.event_id "
                                + "WHERE e.event_id='flow-1'",
                        Integer.class))
                .isEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT e.status FROM central_events e WHERE e.event_id=?",
                        String.class, "flow-1"))
                .isEqualTo("PROCESSED");
        long storedEventId = findStoredId("flow-1");
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT e.provenance FROM central_alerts a "
                                + "JOIN central_detection_results d "
                                + "ON d.id=a.detection_id "
                                + "JOIN central_events e ON e.id=d.event_id "
                                + "WHERE e.event_id='flow-1'",
                        String.class))
                .isEqualTo("UNKNOWN");
        long alertId = jdbcTemplate.queryForObject(
                "SELECT a.id FROM central_alerts a "
                        + "JOIN central_detection_results d "
                        + "ON d.id=a.detection_id "
                        + "JOIN central_events e ON e.id=d.event_id "
                        + "WHERE e.event_id='flow-1'",
                Long.class);
        mockMvc.perform(get("/api/v1/alerts/{id}", alertId)
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eventRecordId").value(storedEventId))
                .andExpect(jsonPath("$.eventId").value("flow-1"))
                .andExpect(jsonPath("$.provenance").value("UNKNOWN"))
                .andExpect(jsonPath("$.incidentIds").isArray());
    }

    @Test
    void eventWithoutMatchingDetectionIsProcessedWithoutAlert() throws Exception {
        submitEvent("""
                {"eventId":"routine-traffic-1","schemaVersion":"1",
                 "sourceKind":"NETWORK_FLOW","eventType":"ROUTINE_TRAFFIC",
                 "sourceAddress":"203.0.113.11","destinationAddress":"10.0.0.5",
                 "sourcePort":49152,"destinationPort":443,
                 "protocol":"TCP","packetCount":2,"byteCount":256,
                 "occurredAt":"2026-11-21T10:00:00Z"}
                """);

        awaitProcessingStatus("routine-traffic-1", "PROCESSED");
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_detection_results d "
                                + "JOIN central_events e ON e.id=d.event_id "
                                + "WHERE e.event_id='routine-traffic-1'",
                        Integer.class))
                .isZero();
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_alerts a "
                                + "JOIN central_events e "
                                + "ON e.id=(SELECT d.event_id "
                                + "FROM central_detection_results d "
                                + "WHERE d.id=a.detection_id) "
                                + "WHERE e.event_id='routine-traffic-1'",
                        Integer.class))
                .isZero();
    }

    @Test
    void generatedAlertPreservesSimulationProvenance() throws Exception {
        submitEvent("""
                {"eventId":"simulation-login-1","schemaVersion":"1",
                 "sourceKind":"NETWORK_FLOW","eventType":"FAILED_LOGIN",
                 "sourceAddress":"203.0.113.12","destinationAddress":"10.0.0.5",
                 "sourcePort":49152,"destinationPort":22,
                 "protocol":"TCP","packetCount":1,"byteCount":128,
                 "provenance":"SIMULATION",
                 "occurredAt":"2026-11-21T10:00:00Z"}
                """);

        awaitProcessingStatus("simulation-login-1", "PROCESSED");
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT e.provenance FROM central_alerts a "
                                + "JOIN central_detection_results d "
                                + "ON d.id=a.detection_id "
                                + "JOIN central_events e ON e.id=d.event_id "
                                + "WHERE e.event_id='simulation-login-1'",
                        String.class))
                .isEqualTo("SIMULATION");
    }

    @RepeatedTest(3)
    void alertPersistenceFailureDoesNotCompleteEventBeforeRetry() throws Exception {
        AtomicBoolean failAlertInsert = new AtomicBoolean(true);
        CountDownLatch alertInsertEntered = new CountDownLatch(1);
        CountDownLatch releaseAlertInsert = new CountDownLatch(1);
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.startsWith("INSERT INTO central_alerts")
                    && failAlertInsert.getAndSet(false)) {
                alertInsertEntered.countDown();
                if (!releaseAlertInsert.await(10, TimeUnit.SECONDS)) {
                    throw new AssertionError("Timed out releasing injected alert failure.");
                }
                throw new DataAccessResourceFailureException(
                        "Injected alert persistence failure.");
            }
            return invocation.callRealMethod();
        }).when(jdbcTemplate).update(anyString(), any(Object[].class));

        submitEvent("""
                {"eventId":"alert-retry-1","schemaVersion":"1",
                 "sourceKind":"NETWORK_FLOW","eventType":"FAILED_LOGIN",
                 "sourceAddress":"203.0.113.13","destinationAddress":"10.0.0.5",
                 "sourcePort":49152,"destinationPort":22,
                 "protocol":"TCP","packetCount":1,"byteCount":128,
                 "occurredAt":"2026-11-21T10:00:00Z"}
                """);

        org.assertj.core.api.Assertions.assertThat(
                        alertInsertEntered.await(5, TimeUnit.SECONDS))
                .isTrue();
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT p.status FROM central_event_processing p "
                                + "JOIN central_events e ON e.id=p.event_id "
                                + "WHERE e.event_id='alert-retry-1'",
                        String.class))
                .isEqualTo("PROCESSING");
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT status FROM central_events WHERE event_id=?",
                        String.class, "alert-retry-1"))
                .isEqualTo("PROCESSING");
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_alerts",
                        Integer.class))
                .isZero();
        releaseAlertInsert.countDown();

        awaitProcessingStatus("alert-retry-1", "RETRY_SCHEDULED");
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_detection_results d "
                                + "JOIN central_events e ON e.id=d.event_id "
                                + "WHERE e.event_id='alert-retry-1'",
                        Integer.class))
                .isZero();
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_alerts",
                        Integer.class))
                .isZero();

        awaitProcessingStatus("alert-retry-1", "PROCESSED");
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_alerts a "
                                + "JOIN central_detection_results d "
                                + "ON d.id=a.detection_id "
                                + "JOIN central_events e ON e.id=d.event_id "
                                + "WHERE e.event_id='alert-retry-1'",
                        Integer.class))
                .isEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT retry_count FROM central_event_processing p "
                                + "JOIN central_events e ON e.id=p.event_id "
                                + "WHERE e.event_id='alert-retry-1'",
                        Integer.class))
                .isEqualTo(1);
    }

    @Test
    void protocolContextsAreReadBackFromStoredEventFields() throws Exception {
        submitEvent("""
                {"eventId":"ipfix-context-1","schemaVersion":"1",
                 "sourceKind":"NETWORK_FLOW","eventType":"IPFIX_FLOW",
                 "sourceAddress":"192.0.2.10","destinationAddress":"198.51.100.10",
                 "sourcePort":1234,"destinationPort":443,
                 "protocol":"TCP","packetCount":4,"byteCount":512,
                 "occurredAt":"2026-11-21T10:00:00Z",
                 "exporterIdentity":"ipfix-edge","exporterIp":"192.0.2.10",
                 "observationDomainId":91,"exporterSequence":17,
                 "interfaceMetadata":"{\\"input\\":3,\\"output\\":4}",
                 "samplingMetadata":"{\\"interval\\":100}",
                 "collectionMetadata":"{\\"ipfixExportTime\\":\\"2026-11-21T09:59:59Z\\",\\"adminToken\\":\\"must-not-be-exposed\\"}"}
                """);
        long ipfixId = findStoredId("ipfix-context-1");

        mockMvc.perform(get("/api/v1/events/{id}", ipfixId)
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.protocolContext.protocol").value("IPFIX"))
                .andExpect(jsonPath("$.protocolContext.exporterIdentity")
                        .value("ipfix-edge"))
                .andExpect(jsonPath("$.protocolContext.observationDomainId")
                        .value(91))
                .andExpect(jsonPath("$.protocolContext.exportMetadata.ipfixExportTime")
                        .value("2026-11-21T09:59:59Z"))
                .andExpect(jsonPath("$.protocolContext.exportMetadata.adminToken")
                        .doesNotExist())
                .andExpect(jsonPath("$.collectionMetadata")
                        .value(org.hamcrest.Matchers.not(
                                org.hamcrest.Matchers.containsString(
                                        "must-not-be-exposed"))));

        submitEvent("""
                {"eventId":"netflow-context-1","schemaVersion":"1",
                 "sourceKind":"NETWORK_FLOW","eventType":"NETFLOW_V9_FLOW",
                 "sourceAddress":"192.0.2.20","destinationAddress":"198.51.100.20",
                 "sourcePort":1234,"destinationPort":443,
                 "protocol":"UDP","packetCount":5,"byteCount":640,
                 "occurredAt":"2026-11-21T10:00:00Z",
                 "exporterIdentity":"netflow-edge","exporterIp":"192.0.2.20",
                 "observationDomainId":44,"exporterSequence":18,
                 "collectionMetadata":"{\\"sourceId\\":44,\\"sysUptimeMillis\\":1200,\\"unixSeconds\\":1795255200}"}
                """);
        long netflowId = findStoredId("netflow-context-1");

        mockMvc.perform(get("/api/v1/events/{id}", netflowId)
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.protocolContext.protocol")
                        .value("NETFLOW_V9"))
                .andExpect(jsonPath("$.protocolContext.sourceId").value(44))
                .andExpect(jsonPath("$.protocolContext.exportMetadata.sysUptimeMillis")
                        .value("1200"));

        submitEvent("""
                {"eventId":"syslog-context-1","schemaVersion":"1",
                 "sourceKind":"SYSLOG","eventType":"SYSLOG_RFC5424",
                 "sourceAddress":"192.0.2.30","protocol":"UDP",
                 "occurredAt":"2026-11-21T10:00:00Z",
                 "exporterIdentity":"syslog-edge","exporterIp":"192.0.2.30",
                 "syslogFacility":"AUTH","syslogSeverity":"NOTICE",
                 "message":"login accepted for analyst; password=secret-value",
                 "structuredAttributes":"{\\"user\\":\\"analyst\\",\\"apiToken\\":\\"secret-value\\"}",
                 "collectionMetadata":"{\\"protocol\\":\\"SYSLOG_RFC5424\\",\\"hostname\\":\\"edge-3\\",\\"appName\\":\\"sshd\\",\\"procId\\":\\"812\\",\\"msgId\\":\\"AUTH-OK\\",\\"originalTimestamp\\":\\"2026-11-21T10:00:00Z\\",\\"timestampFallback\\":false}"}
                """);
        long syslogId = findStoredId("syslog-context-1");

        mockMvc.perform(get("/api/v1/events/{id}", syslogId)
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.protocolContext.protocol")
                        .value("SYSLOG_RFC5424"))
                .andExpect(jsonPath("$.protocolContext.originalMessage")
                        .value("login accepted for analyst; password=[REDACTED]"))
                .andExpect(jsonPath("$.protocolContext.facility").value("AUTH"))
                .andExpect(jsonPath("$.protocolContext.protocolSeverity")
                        .value("NOTICE"))
                .andExpect(jsonPath("$.protocolContext.hostname").value("edge-3"))
                .andExpect(jsonPath("$.protocolContext.structuredData")
                        .value("{\"user\":\"analyst\",\"apiToken\":\"[REDACTED]\"}"));
    }

    @Test
    void eventReadPreservesPermissionBoundariesAndDetectionMetadata() throws Exception {
        submitEvent("""
                {"eventId":"protected-event-1","schemaVersion":"1",
                 "sourceKind":"NETWORK_FLOW","eventType":"IPFIX_FLOW",
                 "sourceAddress":"192.0.2.40","destinationAddress":"198.51.100.40",
                 "sourcePort":1234,"destinationPort":443,
                 "occurredAt":"2026-11-21T10:00:00Z"}
                """);
        long id = findStoredId("protected-event-1");
        String deploymentId = jdbcTemplate.queryForObject(
                "SELECT deployment_id FROM central_events WHERE id=?",
                String.class, id);
        jdbcTemplate.update(
                "INSERT INTO central_detection_results "
                        + "(event_id,deployment_id,rule_code,severity,raw_score,"
                        + "matched_signature,description) VALUES (?,?,?,?,?,?,?)",
                id, deploymentId, "TEST_RULE", "HIGH", 0.9,
                "matched-signature", "Stored detection description");

        mockMvc.perform(get("/api/v1/events/{id}", id)
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detections[*].ruleCode")
                        .value(org.hamcrest.Matchers.hasItem("TEST_RULE")))
                .andExpect(jsonPath("$.detections[*].severity")
                        .value(org.hamcrest.Matchers.hasItem("HIGH")));

        mockMvc.perform(get("/api/v1/events/{id}", id)
                        .with(SecurityMockMvcRequestPostProcessors.user("responder")
                                .roles("INCIDENT_RESPONDER")))
                .andExpect(status().isForbidden());
    }

    private void submitEvent(String event) throws Exception {
        mockMvc.perform(post("/api/v1/events")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("{\"events\":[" + event + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(1));
    }

    private long findStoredId(String eventId) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM central_events WHERE event_id=?",
                Long.class, eventId);
    }

    @Test
    void processingRowInsertFailureRollsBackEventAndRetryIsIdempotent() throws Exception {
        String body = """
                {"events":[{
                  "eventId":"atomicity-flow-1","schemaVersion":"1",
                  "sourceKind":"NETWORK_FLOW","eventType":"FAILED_LOGIN",
                  "sourceAddress":"203.0.113.20","destinationAddress":"10.0.0.6",
                  "sourcePort":49153,"destinationPort":22,"protocol":"TCP",
                  "packetCount":2,"byteCount":256,
                  "occurredAt":"2026-11-21T10:00:00Z"
                }]}
                """;

        jdbcTemplate.execute("ALTER TABLE central_event_processing "
                + "ADD CONSTRAINT ck_test_reject_processing_insert CHECK (1 = 0)");
        try {
            mockMvc.perform(post("/api/v1/events")
                            .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                    .roles("SECURITY_ANALYST"))
                            .contentType("application/json")
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.acceptedCount").value(0))
                    .andExpect(jsonPath("$.rejectedCount").value(1))
                    .andExpect(jsonPath("$.rejected[0].code").value("PERSISTENCE_ERROR"));

            org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM central_events", Integer.class))
                    .isZero();
            org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM central_event_processing", Integer.class))
                    .isZero();
        } finally {
            jdbcTemplate.execute("ALTER TABLE central_event_processing "
                    + "DROP CONSTRAINT ck_test_reject_processing_insert");
        }

        mockMvc.perform(post("/api/v1/events")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(1))
                .andExpect(jsonPath("$.duplicateCount").value(0))
                .andExpect(jsonPath("$.rejectedCount").value(0));

        mockMvc.perform(post("/api/v1/events")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(0))
                .andExpect(jsonPath("$.duplicateCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(0));

        awaitProcessingStatus("atomicity-flow-1", "PROCESSED");
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_events", Integer.class))
                .isEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_event_processing", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void processingWriteFailureRollsBackDetectionsAndSchedulesConsistentRetry()
            throws Exception {
        AtomicBoolean failEventStatusUpdate = new AtomicBoolean(true);
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.startsWith(
                    "UPDATE central_events SET status='PROCESSED'")
                    && failEventStatusUpdate.getAndSet(false)) {
                throw new DataAccessResourceFailureException(
                        "Injected event status update failure.");
            }
            return invocation.callRealMethod();
        }).when(jdbcTemplate).update(anyString(), any(Object[].class));

        mockMvc.perform(post("/api/v1/events/single")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("""
                                {"eventId":"worker-atomicity-1",
                                 "sourceKind":"NETWORK_FLOW",
                                 "eventType":"FAILED_LOGIN",
                                 "sourceAddress":"203.0.113.56",
                                 "destinationAddress":"10.0.0.5",
                                 "sourcePort":49152,"destinationPort":22,
                                 "protocol":"TCP","packetCount":1,"byteCount":64,
                                 "occurredAt":"2026-11-21T10:00:00Z"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(1));

        awaitProcessingStatus("worker-atomicity-1", "RETRY_SCHEDULED");
        org.assertj.core.api.Assertions.assertThat(failEventStatusUpdate.get())
                .isFalse();
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_detection_results d "
                                + "JOIN central_events e ON e.id=d.event_id "
                                + "WHERE e.event_id='worker-atomicity-1'",
                        Integer.class))
                .isZero();
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT e.status FROM central_events e "
                                + "WHERE e.event_id='worker-atomicity-1'",
                        String.class))
                .isEqualTo("RETRY_SCHEDULED");
    }

    @Test
    void invalidNetworkAddressAndMalformedTimestampAreRejectedSafely() throws Exception {
        mockMvc.perform(post("/api/v1/events/single")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("""
                                {"eventId":"bad-address","schemaVersion":"1",
                                 "sourceKind":"NETWORK_FLOW","eventType":"PORT_PROBE",
                                 "sourceAddress":"999.0.0.1","destinationAddress":"10.0.0.5",
                                 "sourcePort":49152,"destinationPort":22,"protocol":"TCP",
                                 "occurredAt":"2026-11-21T10:00:00Z"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.rejected[0].code").value("INVALID_EVENT"));

        mockMvc.perform(post("/api/v1/events/single")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("""
                                {"eventId":"bad-time","schemaVersion":"1",
                                 "sourceKind":"SYSLOG","eventType":"SECURITY_LOG",
                                 "sourceAddress":"10.0.0.1","message":"login failed",
                                 "occurredAt":"1900-01-01T00:00:00Z"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectedCount").value(1));
    }

    @Test
    void acceptsAndPersistsAnEmptyRfc5424Message() throws Exception {
        String body = """
                {"eventId":"syslog-empty-message","schemaVersion":"1",
                 "sourceKind":"SYSLOG","eventType":"SYSLOG_RFC5424",
                 "sourceAddress":"127.0.0.1","exporterIdentity":"test-host",
                 "protocol":"UDP","syslogFacility":"0","syslogSeverity":"5",
                 "message":"","structuredAttributes":"{\\"elements\\":[]}",
                 "deduplicationKey":"syslog-empty-message",
                 "provenance":"SIMULATION","occurredAt":"%s"}
                """.formatted(Instant.now());

        mockMvc.perform(post("/api/v1/events/single")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(0));

        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT message FROM central_events WHERE event_id = ?",
                        String.class,
                        "syslog-empty-message"))
                .isEmpty();
    }

    @Test
    void unsupportedSchemaAndOversizedBatchAreRejected() throws Exception {
        mockMvc.perform(post("/api/v1/events/single")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("""
                                {"eventId":"bad-schema","schemaVersion":"999",
                                 "sourceKind":"SYSLOG","eventType":"SECURITY_LOG",
                                 "sourceAddress":"10.0.0.1","message":"login failed",
                                 "occurredAt":"2026-11-21T10:00:00Z"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.rejected[0].message")
                        .value("Unsupported event schema version."));

        StringBuilder many = new StringBuilder("{\"events\":[");
        for (int i = 0; i <= 100; i++) {
            if (i > 0) many.append(',');
            many.append("""
                    {"eventId":"overflow-%d","sourceKind":"SYSLOG",
                     "eventType":"SECURITY_LOG","sourceAddress":"10.0.0.1",
                     "message":"login","occurredAt":"2026-11-21T10:00:00Z"}
                    """.formatted(i));
        }
        many.append("]}");

        mockMvc.perform(post("/api/v1/events")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content(many.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void eventAndForgeryHeadersRequireServerAuthorization() throws Exception {
        mockMvc.perform(post("/api/v1/events")
                        .header("X-Organization-ID", "attacker-org")
                        .header("X-Correlation-ID", "event-401")
                        .contentType("application/json")
                        .content("""
                                {"events":[]}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/events")
                        .with(SecurityMockMvcRequestPostProcessors.user("auditor")
                                .roles("READ_ONLY_AUDITOR"))
                        .header("X-Organization-ID", "attacker-org")
                        .header("X-Role", "NETWORK_ADMIN")
                        .contentType("application/json")
                        .content("""
                                {"events":[{"eventId":"auditor-test","sourceKind":"SYSLOG",
                                  "eventType":"SECURITY_LOG","sourceAddress":"10.0.0.1",
                                  "message":"login","occurredAt":"2026-11-21T10:00:00Z"}]}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void deterministicDetectionResultIsPersistedForAcceptedEvent() throws Exception {
        mockMvc.perform(post("/api/v1/events/single")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("""
                                {"eventId":"detect-1","sourceKind":"NETWORK_FLOW",
                                 "eventType":"FAILED_LOGIN","sourceAddress":"203.0.113.55",
                                 "destinationAddress":"10.0.0.5","sourcePort":49152,
                                 "destinationPort":22,"protocol":"TCP","packetCount":1,
                                 "byteCount":64,"occurredAt":"2026-11-21T10:00:00Z"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(1));

        org.awaitility.Awaitility.await().untilAsserted(() -> {
            org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                            "SELECT COUNT(*) FROM central_detection_results "
                                    + "WHERE rule_code='FAILED_LOGIN'",
                            Integer.class))
                    .isGreaterThanOrEqualTo(1);
            org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                            "SELECT p.status FROM central_event_processing p "
                                    + "JOIN central_events e ON e.id=p.event_id "
                                    + "WHERE e.event_id='detect-1'",
                            String.class))
                    .isEqualTo("PROCESSED");
        });
    }

    private void awaitProcessingStatus(String eventId, String expectedStatus) {
        org.awaitility.Awaitility.await().untilAsserted(() ->
                org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                                "SELECT p.status FROM central_event_processing p "
                                        + "JOIN central_events e ON e.id=p.event_id "
                                        + "WHERE e.event_id=?",
                                String.class, eventId))
                        .isEqualTo(expectedStatus));
    }
}
