package com.cybnexis.service.api.v1;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.ResultSet;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:3306/cybnexis_local"
                + "?serverTimezone=UTC&sslMode=DISABLED&useUnicode=true"
                + "&characterEncoding=UTF-8",
        "spring.datasource.username=cybnexis_local",
        "spring.datasource.password=${CYBNEXIS_DATABASE_PASSWORD:}",
        "spring.flyway.enabled=false",
        "server.port=0"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@EnabledIfSystemProperty(
        named = "cybnexis.mariadb.atomicity.enabled",
        matches = "true")
class MariaDbEventAtomicityIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @SpyBean
    private JdbcTemplate jdbcTemplate;

    @Test
    void mariaDbTransactionsRollbackFailuresAndKeepRetriesConsistent()
            throws Exception {
        assertMariaDbTargetAndTransactionalTables();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM central_event_processing "
                        + "WHERE status IN ('QUEUED','PROCESSING','RETRY_SCHEDULED')",
                Integer.class))
                .as("pre-existing queued work must not be changed by this test")
                .isZero();

        Counts baseline = counts();
        String runId = UUID.randomUUID().toString().replace("-", "");
        String ingestionEventId = "mariadb-ingestion-" + runId;
        String detectionFailureEventId = "mariadb-detection-failure-" + runId;
        String statusFailureEventId = "mariadb-status-failure-" + runId;
        AtomicReference<FailurePoint> failurePoint =
                new AtomicReference<>(FailurePoint.PROCESSING_ROW_INSERT);
        AtomicBoolean insertionTransactionActive = new AtomicBoolean();
        AtomicBoolean detectionTransactionActive = new AtomicBoolean();
        AtomicBoolean detectionFailureTransactionActive = new AtomicBoolean();
        AtomicBoolean processedUpdateTransactionActive = new AtomicBoolean();
        AtomicBoolean statusFailureTransactionActive = new AtomicBoolean();
        AtomicBoolean retryProcessingUpdateTransactionActive = new AtomicBoolean();
        AtomicBoolean retryEventUpdateTransactionActive = new AtomicBoolean();

        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            boolean transactionActive =
                    TransactionSynchronizationManager.isActualTransactionActive();
            if (sql.startsWith("INSERT INTO central_event_processing")) {
                insertionTransactionActive.set(transactionActive);
                if (failurePoint.compareAndSet(
                        FailurePoint.PROCESSING_ROW_INSERT, FailurePoint.NONE)) {
                    throw new DataAccessResourceFailureException(
                            "Injected processing-row insert failure.");
                }
            }
            if (sql.startsWith("INSERT INTO central_detection_results")) {
                detectionTransactionActive.set(transactionActive);
                if (failurePoint.compareAndSet(
                        FailurePoint.DETECTION_INSERT, FailurePoint.NONE)) {
                    detectionFailureTransactionActive.set(transactionActive);
                    throw new DataAccessResourceFailureException(
                            "Injected detection insert failure.");
                }
            }
            if (sql.equals(
                    "UPDATE central_events SET status='PROCESSED' WHERE id=?")) {
                processedUpdateTransactionActive.set(transactionActive);
                if (failurePoint.compareAndSet(
                        FailurePoint.PROCESSED_EVENT_UPDATE, FailurePoint.NONE)) {
                    statusFailureTransactionActive.set(transactionActive);
                    throw new DataAccessResourceFailureException(
                            "Injected processed-event update failure.");
                }
            }
            if (sql.startsWith(
                    "UPDATE central_event_processing SET status=?, retry_count=")) {
                retryProcessingUpdateTransactionActive.set(transactionActive);
            }
            if (sql.equals("UPDATE central_events SET status=? WHERE id=?")) {
                retryEventUpdateTransactionActive.set(transactionActive);
            }
            return invocation.callRealMethod();
        }).when(jdbcTemplate).update(anyString(), any(Object[].class));

        String ingestionBody = eventBody(ingestionEventId);
        postEvents(ingestionBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(0))
                .andExpect(jsonPath("$.rejectedCount").value(1))
                .andExpect(jsonPath("$.rejected[0].code").value("PERSISTENCE_ERROR"));

        assertThat(insertionTransactionActive.get()).isTrue();
        assertThat(counts())
                .as("injected insert failure must leave all event tables unchanged")
                .isEqualTo(baseline);
        assertThat(countForEvent(ingestionEventId)).isZero();

        failurePoint.set(FailurePoint.NONE);
        postEvents(ingestionBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(1))
                .andExpect(jsonPath("$.duplicateCount").value(0))
                .andExpect(jsonPath("$.rejectedCount").value(0));
        awaitProcessingStatus(ingestionEventId, "PROCESSED");

        postEvents(ingestionBody)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(0))
                .andExpect(jsonPath("$.duplicateCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(0));
        assertThat(countForEvent(ingestionEventId)).isEqualTo(1);
        assertThat(processingRowsForEvent(ingestionEventId)).isEqualTo(1);

        Counts afterIngestion = counts();
        assertThat(afterIngestion.events()).isEqualTo(baseline.events() + 1);
        assertThat(afterIngestion.processingRows())
                .isEqualTo(baseline.processingRows() + 1);
        assertThat(afterIngestion.orphanEvents()).isEqualTo(baseline.orphanEvents());

        failurePoint.set(FailurePoint.DETECTION_INSERT);
        postEvents(eventBody(detectionFailureEventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(0));

        awaitProcessingStatus(detectionFailureEventId, "RETRY_SCHEDULED");
        assertThat(detectionRowsForEvent(detectionFailureEventId)).isZero();
        ProcessingState detectionRetryState = processingState(detectionFailureEventId);
        assertThat(detectionRetryState.eventStatus()).isEqualTo("RETRY_SCHEDULED");
        assertThat(detectionRetryState.processingStatus()).isEqualTo("RETRY_SCHEDULED");
        assertThat(detectionRetryState.attemptCount()).isEqualTo(1);
        assertThat(detectionRetryState.retryCount()).isEqualTo(1);
        assertThat(detectionRetryState.lastErrorCode())
                .isEqualTo("DataAccessResourceFailureException");
        assertThat(detectionFailureTransactionActive.get()).isTrue();
        assertThat(retryProcessingUpdateTransactionActive.get()).isTrue();
        assertThat(retryEventUpdateTransactionActive.get()).isTrue();

        Counts afterDetectionRollback = counts();
        assertThat(afterDetectionRollback.events()).isEqualTo(baseline.events() + 2);
        assertThat(afterDetectionRollback.processingRows())
                .isEqualTo(baseline.processingRows() + 2);
        assertThat(afterDetectionRollback.detectionRows())
                .isEqualTo(afterIngestion.detectionRows());
        assertThat(afterDetectionRollback.orphanEvents())
                .isEqualTo(baseline.orphanEvents());

        awaitProcessingStatus(detectionFailureEventId, "PROCESSED");
        ProcessingState detectionRecoveredState =
                processingState(detectionFailureEventId);
        assertThat(detectionRecoveredState.eventStatus()).isEqualTo("PROCESSED");
        assertThat(detectionRecoveredState.processingStatus()).isEqualTo("PROCESSED");
        assertThat(detectionRecoveredState.attemptCount()).isEqualTo(2);
        assertThat(detectionRecoveredState.retryCount()).isEqualTo(1);
        assertThat(detectionRowsForEvent(detectionFailureEventId)).isEqualTo(1);

        failurePoint.set(FailurePoint.PROCESSED_EVENT_UPDATE);
        postEvents(eventBody(statusFailureEventId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.acceptedCount").value(1))
                .andExpect(jsonPath("$.rejectedCount").value(0));

        awaitProcessingStatus(statusFailureEventId, "RETRY_SCHEDULED");
        assertThat(detectionRowsForEvent(statusFailureEventId)).isZero();
        ProcessingState statusRetryState = processingState(statusFailureEventId);
        assertThat(statusRetryState.eventStatus()).isEqualTo("RETRY_SCHEDULED");
        assertThat(statusRetryState.processingStatus()).isEqualTo("RETRY_SCHEDULED");
        assertThat(statusRetryState.attemptCount()).isEqualTo(1);
        assertThat(statusRetryState.retryCount()).isEqualTo(1);
        assertThat(statusRetryState.lastErrorCode())
                .isEqualTo("DataAccessResourceFailureException");

        assertThat(detectionTransactionActive.get()).isTrue();
        assertThat(statusFailureTransactionActive.get()).isTrue();
        assertThat(processedUpdateTransactionActive.get()).isTrue();

        Counts afterProcessedUpdateRollback = counts();
        assertThat(afterProcessedUpdateRollback.events())
                .isEqualTo(baseline.events() + 3);
        assertThat(afterProcessedUpdateRollback.processingRows())
                .isEqualTo(baseline.processingRows() + 3);
        assertThat(afterProcessedUpdateRollback.detectionRows())
                .isEqualTo(afterDetectionRollback.detectionRows() + 1);
        assertThat(afterProcessedUpdateRollback.orphanEvents())
                .isEqualTo(baseline.orphanEvents());

        awaitProcessingStatus(statusFailureEventId, "PROCESSED");
        ProcessingState statusRecoveredState = processingState(statusFailureEventId);
        assertThat(statusRecoveredState.eventStatus()).isEqualTo("PROCESSED");
        assertThat(statusRecoveredState.processingStatus()).isEqualTo("PROCESSED");
        assertThat(statusRecoveredState.attemptCount()).isEqualTo(2);
        assertThat(statusRecoveredState.retryCount()).isEqualTo(1);
        assertThat(detectionRowsForEvent(statusFailureEventId)).isEqualTo(1);
        assertThat(failurePoint.get()).isEqualTo(FailurePoint.NONE);

        Counts finalCounts = counts();
        assertThat(finalCounts.events()).isEqualTo(baseline.events() + 3);
        assertThat(finalCounts.processingRows())
                .isEqualTo(baseline.processingRows() + 3);
        assertThat(finalCounts.detectionRows())
                .isEqualTo(baseline.detectionRows() + 3);
        assertThat(finalCounts.orphanEvents()).isEqualTo(baseline.orphanEvents());

        System.out.printf(
                "MARIADB_ATOMICITY database=cybnexis_local version=10.4.32-MariaDB "
                        + "ingestionEventId=%s detectionFailureEventId=%s "
                        + "statusFailureEventId=%s baseline=%s "
                        + "afterDetectionRollback=%s afterStatusRollback=%s "
                        + "final=%s%n",
                ingestionEventId, detectionFailureEventId, statusFailureEventId,
                baseline, afterDetectionRollback, afterProcessedUpdateRollback,
                finalCounts);
    }

    private void assertMariaDbTargetAndTransactionalTables() {
        String[] identity = jdbcTemplate.queryForObject(
                "SELECT DATABASE(), VERSION(), CURRENT_USER()",
                (ResultSet rs, int rowNum) -> new String[] {
                        rs.getString(1), rs.getString(2), rs.getString(3)
                });
        assertThat(identity[0]).isEqualTo("cybnexis_local");
        assertThat(identity[1]).matches("10\\.4\\.32-MariaDB.*");
        assertThat(identity[2]).isEqualTo("cybnexis_local@127.0.0.1");

        assertThat(jdbcTemplate.queryForList(
                "SELECT engine FROM information_schema.tables "
                        + "WHERE table_schema=DATABASE() "
                        + "AND table_name IN ('central_events', "
                        + "'central_event_processing', 'central_detection_results')",
                String.class))
                .hasSize(3)
                .containsOnly("InnoDB");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE success=1",
                Integer.class))
                .isEqualTo(4);
    }

    private Counts counts() {
        return new Counts(
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_events", Integer.class),
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_event_processing", Integer.class),
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_detection_results", Integer.class),
                jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_events e "
                                + "LEFT JOIN central_event_processing p "
                                + "ON p.event_id=e.id WHERE p.event_id IS NULL",
                        Integer.class));
    }

    private int countForEvent(String eventId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM central_events WHERE event_id=?",
                Integer.class, eventId);
    }

    private int processingRowsForEvent(String eventId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM central_event_processing p "
                        + "JOIN central_events e ON e.id=p.event_id "
                        + "WHERE e.event_id=?",
                Integer.class, eventId);
    }

    private int detectionRowsForEvent(String eventId) {
        return jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM central_detection_results d "
                        + "JOIN central_events e ON e.id=d.event_id "
                        + "WHERE e.event_id=?",
                Integer.class, eventId);
    }

    private void awaitProcessingStatus(String eventId, String expectedStatus) {
        org.awaitility.Awaitility.await()
                .atMost(Duration.ofSeconds(20))
                .untilAsserted(() -> assertThat(processingState(eventId).processingStatus())
                        .isEqualTo(expectedStatus));
    }

    private ProcessingState processingState(String eventId) {
        return jdbcTemplate.queryForObject(
                "SELECT e.status, p.status, p.attempt_count, p.retry_count, "
                        + "p.last_error_code FROM central_events e "
                        + "JOIN central_event_processing p ON p.event_id=e.id "
                        + "WHERE e.event_id=?",
                (rs, rowNum) -> new ProcessingState(
                        rs.getString(1),
                        rs.getString(2),
                        rs.getInt(3),
                        rs.getInt(4),
                        rs.getString(5)),
                eventId);
    }

    private org.springframework.test.web.servlet.ResultActions postEvents(String body)
            throws Exception {
        return mockMvc.perform(post("/api/v1/events")
                .with(SecurityMockMvcRequestPostProcessors.user("mariadb-atomicity-test")
                        .roles("SECURITY_ANALYST"))
                .contentType("application/json")
                .content(body));
    }

    private String eventBody(String eventId) {
        return """
                {"events":[{
                  "eventId":"%s","schemaVersion":"1",
                  "sourceKind":"NETWORK_FLOW","eventType":"FAILED_LOGIN",
                  "sourceAddress":"203.0.113.201","destinationAddress":"198.51.100.201",
                  "sourcePort":49152,"destinationPort":22,"protocol":"TCP",
                  "packetCount":1,"byteCount":64,
                  "occurredAt":"2026-11-21T10:00:00Z"
                }]}
                """.formatted(eventId);
    }

    private enum FailurePoint {
        NONE,
        PROCESSING_ROW_INSERT,
        DETECTION_INSERT,
        PROCESSED_EVENT_UPDATE
    }

    private record Counts(int events, int processingRows,
                          int detectionRows, int orphanEvents) {
    }

    private record ProcessingState(String eventStatus, String processingStatus,
                                   int attemptCount, int retryCount,
                                   String lastErrorCode) {
    }
}
