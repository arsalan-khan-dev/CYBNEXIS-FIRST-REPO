package com.cybnexis.service.persistence;

import com.cybnexis.service.persistence.deployment.DeploymentDatabaseIdentityService;
import com.cybnexis.service.persistence.deployment.DeploymentIdentityRepository;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.exception.FlywayValidateException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.profiles.active=test",
        "server.port=0",
        "spring.datasource.url=jdbc:h2:mem:cybnexisdbintegration;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "cybnexis.deployment.id=h2-integration"
})
@ActiveProfiles("test")
class H2DatabaseIntegrationTests {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Flyway flyway;

    @Autowired
    private DeploymentIdentityRepository deploymentIdentityRepository;

    @Autowired
    private DeploymentDatabaseIdentityService deploymentIdentityService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void migrationRecordsAndSeedsExactlyTheTrustedDeploymentIdentity() throws SQLException {
        assertThat(deploymentIdentityRepository.findDeploymentIds())
                .containsExactly("h2-integration");
        assertThat(flyway.info().applied()).extracting("version")
                .extracting(Object::toString).containsExactly("1", "2", "3", "4", "5");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT last_verified_at FROM service_deployment WHERE singleton_id = 1",
                Timestamp.class)).isNotNull();
    }

    @Test
    void repeatedMigrationIsIdempotentAndChecksumValidationFailsClosed() throws SQLException {
        flyway.migrate();
        assertThat(flyway.info().applied()).extracting("version")
                .extracting(Object::toString).containsExactly("1", "2", "3", "4", "5");

        String historyTable = quotedFlywayHistoryTable();
        Integer checksum = jdbcTemplate.queryForObject(
                "SELECT " + quotedIdentifier("checksum") + " FROM " + historyTable
                        + " WHERE " + quotedIdentifier("version") + " = '1'",
                Integer.class);
        jdbcTemplate.update(
                "UPDATE " + historyTable + " SET " + quotedIdentifier("checksum")
                        + " = ? WHERE " + quotedIdentifier("version") + " = '1'",
                checksum + 1);
        try {
            assertThatThrownBy(flyway::validate)
                    .isInstanceOf(FlywayValidateException.class);
        } finally {
            jdbcTemplate.update(
                    "UPDATE " + historyTable + " SET " + quotedIdentifier("checksum")
                            + " = ? WHERE " + quotedIdentifier("version") + " = '1'",
                    checksum);
        }
    }

    @Test
    void primaryAndUniqueConstraintsRejectDuplicateDeploymentRows() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO service_deployment (singleton_id, deployment_id) VALUES (?, ?)",
                2, "h2-integration"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO service_deployment (singleton_id, deployment_id) VALUES (?, ?)",
                1, "other-deployment"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void deploymentCheckCommitsAndRollsBackWithinSpringTransactions() {
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        jdbcTemplate.update(
                "UPDATE service_deployment SET last_verified_at = NULL WHERE singleton_id = 1");

        assertThatThrownBy(() -> transactions.execute(status -> {
            deploymentIdentityService.verifyAndRecordStartup();
            throw new IllegalStateException("rollback test");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT last_verified_at FROM service_deployment WHERE singleton_id = 1",
                Timestamp.class)).isNull();

        deploymentIdentityService.verifyAndRecordStartup();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT last_verified_at FROM service_deployment WHERE singleton_id = 1",
                Timestamp.class)).isNotNull();
    }

    @Test
    void v4TelemetryCollectionColumnsExist() {
        assertThat(jdbcTemplate.queryForList(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_name = 'CENTRAL_EVENTS'",
                String.class))
                .contains("PROVENANCE", "COLLECTOR_ID", "EXPORTER_IP",
                        "OBSERVATION_DOMAIN_ID", "EXPORTER_SEQUENCE",
                        "INGESTION_TIMESTAMP", "COLLECTION_METADATA");
    }

    @Test
    void mismatchedConfiguredDeploymentIsRejected() {
        jdbcTemplate.update(
                "UPDATE service_deployment SET deployment_id = ? WHERE singleton_id = 1",
                "different-deployment");
        try {
            assertThatThrownBy(deploymentIdentityService::verifyAndRecordStartup)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("does not match");
        } finally {
            jdbcTemplate.update(
                    "UPDATE service_deployment SET deployment_id = ? WHERE singleton_id = 1",
                    "h2-integration");
        }
    }

    @Test
    void v2DomainSchemaAndConstraintsExist() {
        assertThat(jdbcTemplate.queryForList(
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema = 'PUBLIC' "
                        + "AND table_name LIKE 'CENTRAL_%'",
                String.class))
                .containsExactlyInAnyOrder(
                        "CENTRAL_ALERTS",
                        "CENTRAL_INCIDENTS",
                        "CENTRAL_INCIDENT_ALERT_LINKS",
                        "CENTRAL_AUDIT_EVENTS",
                        "CENTRAL_EVENTS",
                        "CENTRAL_EVENT_PROCESSING",
                        "CENTRAL_DETECTION_RESULTS");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO central_incidents "
                        + "(title,severity,status) VALUES (?,?,?)",
                "invalid", "UNKNOWN", "OPEN"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    private String quotedFlywayHistoryTable() throws SQLException {
        return quotedIdentifier("flyway_schema_history");
    }

    private String quotedIdentifier(String identifier) throws SQLException {
        try (var connection = jdbcTemplate.getDataSource().getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            String quote = metadata.getIdentifierQuoteString().trim();
            return quote + identifier + quote;
        }
    }
}
