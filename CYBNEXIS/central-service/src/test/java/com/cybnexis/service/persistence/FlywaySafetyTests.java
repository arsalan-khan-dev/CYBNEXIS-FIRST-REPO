package com.cybnexis.service.persistence;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FlywaySafetyTests {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    DataSourceAutoConfiguration.class,
                    FlywayAutoConfiguration.class))
            .withPropertyValues(
                    "spring.datasource.url=jdbc:h2:mem:flyway-safety;MODE=MySQL;DB_CLOSE_DELAY=-1",
                    "spring.datasource.username=sa",
                    "spring.datasource.password=",
                    "spring.flyway.enabled=true",
                    "spring.flyway.locations=classpath:db/migration-failure");

    @Test
    void failedMigrationPreventsApplicationContextStartup() {
        contextRunner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure())
                    .hasStackTraceContaining("Script V1__intentional_test_failure.sql failed");
        });
    }

    @Test
    void nonEmptyLegacySchemaIsRejectedBeforeFlywayCreatesHistory() {
        EmbeddedDatabase database = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .setName("legacy-schema-" + UUID.randomUUID())
                .build();
        try {
            JdbcTemplate jdbcTemplate = new JdbcTemplate(database);
            jdbcTemplate.execute("CREATE TABLE users (id INT PRIMARY KEY)");
            Flyway flyway = Flyway.configure()
                    .dataSource(database)
                    .locations("classpath:db/migration")
                    .placeholders(java.util.Map.of("deploymentId", "local-dev"))
                    .load();

            assertThatThrownBy(() ->
                    new CentralServiceFlywayMigrationStrategy(database).migrate(flyway))
                    .hasMessageContaining("objects outside the central-service schema");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM users", Integer.class)).isZero();
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES "
                            + "WHERE TABLE_SCHEMA = 'PUBLIC' "
                            + "AND UPPER(TABLE_NAME) = 'FLYWAY_SCHEMA_HISTORY'",
                    Integer.class)).isZero();
        } finally {
            database.shutdown();
        }
    }

    @Test
    void legacyObjectsAreRejectedEvenWhenAnUnrelatedFlywayTableExists() {
        EmbeddedDatabase database = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .setName("legacy-history-" + UUID.randomUUID())
                .build();
        try {
            JdbcTemplate jdbcTemplate = new JdbcTemplate(database);
            jdbcTemplate.execute("CREATE TABLE users (id INT PRIMARY KEY)");
            jdbcTemplate.execute(
                    "CREATE TABLE flyway_schema_history (installed_rank INT PRIMARY KEY)");
            Flyway flyway = Flyway.configure()
                    .dataSource(database)
                    .locations("classpath:db/migration")
                    .placeholders(java.util.Map.of("deploymentId", "local-dev"))
                    .load();

            assertThatThrownBy(() ->
                    new CentralServiceFlywayMigrationStrategy(database).migrate(flyway))
                    .hasMessageContaining("objects outside the central-service schema");
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM users", Integer.class)).isZero();
            assertThat(jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES "
                            + "WHERE TABLE_SCHEMA = 'PUBLIC' "
                            + "AND UPPER(TABLE_NAME) = 'SERVICE_DEPLOYMENT'",
                    Integer.class)).isZero();
        } finally {
            database.shutdown();
        }
    }
}
