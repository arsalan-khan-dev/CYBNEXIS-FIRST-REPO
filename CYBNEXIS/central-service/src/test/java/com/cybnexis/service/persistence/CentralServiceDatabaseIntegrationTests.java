package com.cybnexis.service.persistence;

import com.cybnexis.service.persistence.deployment.DeploymentDatabaseIdentityService;
import com.cybnexis.service.persistence.deployment.DeploymentIdentityRepository;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.flywaydb.core.api.exception.FlywayValidateException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.sql.Timestamp;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = "cybnexis.deployment.id=mysql-integration")
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class CentralServiceDatabaseIntegrationTests {

    @Container
    private static final MySQLContainer<?> MYSQL =
            new MySQLContainer<>("mysql:8.4.4");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
        registry.add("spring.datasource.username", MYSQL::getUsername);
        registry.add("spring.datasource.password", MYSQL::getPassword);
    }

    @Autowired
    private DataSource dataSource;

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
    void mysqlVersionAndFlywayMigrationAreVerified() throws Exception {
        try (var connection = dataSource.getConnection()) {
            assertThat(connection.getMetaData().getDatabaseProductVersion())
                    .startsWith("8.4.4");
        }

        assertThat(deploymentIdentityRepository.findDeploymentIds())
                .containsExactly("mysql-integration");
        assertThat(flyway.info().applied()).extracting("version")
                .extracting(Object::toString).containsExactly("1", "2", "3");
        assertThat(jdbcTemplate.queryForObject(
                "SELECT last_verified_at FROM service_deployment WHERE singleton_id = 1",
                Timestamp.class)).isNotNull();
    }

    @Test
    void repeatedMigrationDoesNotReapplySuccessfulVersion() throws SQLException {
        flyway.migrate();

        assertThat(flyway.info().applied()).extracting("version")
                .extracting(Object::toString).containsExactly("1", "2", "3");
    }

    @Test
    void flywayDetectsChangedAppliedMigrationChecksum() throws SQLException {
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
    void databaseIdentityUsesParameterizedQueriesAndEnforcesUniqueKeys() {
        assertThat(deploymentIdentityRepository.findDeploymentIds())
                .containsExactly("mysql-integration");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO service_deployment (singleton_id, deployment_id) VALUES (?, ?)",
                2, "mysql-integration"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO service_deployment (singleton_id, deployment_id) VALUES (?, ?)",
                1, "other-deployment"))
                .isInstanceOf(org.springframework.dao.DataIntegrityViolationException.class);
    }

    @Test
    void startupVerificationCommitsAndRollsBackAtomically() {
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
    void unrelatedLegacyObjectsAreRejectedWithoutMutation() {
        jdbcTemplate.execute("CREATE TABLE desktop_users_probe (id INT PRIMARY KEY)");
        jdbcTemplate.update("INSERT INTO desktop_users_probe (id) VALUES (17)");
        try {
            assertThatThrownBy(() ->
                    new CentralServiceFlywayMigrationStrategy(dataSource).migrate(flyway))
                    .isInstanceOf(FlywayException.class)
                    .hasMessageContaining("objects outside the central-service schema");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM desktop_users_probe WHERE id = 17",
                    Integer.class)).isEqualTo(1);
            assertThat(deploymentIdentityRepository.findDeploymentIds())
                    .containsExactly("mysql-integration");
        } finally {
            jdbcTemplate.execute("DROP TABLE desktop_users_probe");
        }
    }

    private String quotedFlywayHistoryTable() throws SQLException {
        return quotedIdentifier("flyway_schema_history");
    }

    private String quotedIdentifier(String identifier) throws SQLException {
        try (var connection = dataSource.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            String quote = metadata.getIdentifierQuoteString().trim();
            return quote + identifier + quote;
        }
    }
}
