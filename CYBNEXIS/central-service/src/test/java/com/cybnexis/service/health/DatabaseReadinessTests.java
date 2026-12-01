package com.cybnexis.service.health;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import javax.sql.DataSource;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseReadinessTests {

    @Test
    void reportsUnavailableWhenConnectionFails() {
        DataSource dataSource = new javax.sql.DataSource() {
            public java.sql.Connection getConnection() throws java.sql.SQLException {
                throw new java.sql.SQLException("test unavailable");
            }
            public java.sql.Connection getConnection(String username, String password)
                    throws java.sql.SQLException {
                throw new java.sql.SQLException("test unavailable");
            }
            public <T> T unwrap(Class<T> iface) throws java.sql.SQLException {
                throw new java.sql.SQLException("unsupported");
            }
            public boolean isWrapperFor(Class<?> iface) {
                return false;
            }
            public java.util.logging.Logger getParentLogger() {
                return java.util.logging.Logger.getGlobal();
            }
            public void setLogWriter(java.io.PrintWriter out) {}
            public java.io.PrintWriter getLogWriter() throws java.sql.SQLException {
                return null;
            }
            public void setLoginTimeout(int seconds) {}
            public int getLoginTimeout() throws java.sql.SQLException {
                return 0;
            }
        };

        DatabaseReadiness readiness =
                new DatabaseReadiness(Optional.of(dataSource), "jdbc:test");

        DatabaseReadiness.Result result = readiness.check();
        assertThat(result.ready()).isFalse();
        assertThat(result.configured()).isTrue();
        assertThat(result.available()).isFalse();
    }

    @Test
    void reportsReadyWhenH2ConnectionIsValid() {
        DataSource dataSource = new EmbeddedDatabaseBuilder()
                .setType(EmbeddedDatabaseType.H2)
                .build();
        DatabaseReadiness readiness =
                new DatabaseReadiness(Optional.of(dataSource), "jdbc:h2:mem:test");

        DatabaseReadiness.Result result = readiness.check();
        assertThat(result.ready()).isTrue();
        assertThat(result.configured()).isTrue();
        assertThat(result.available()).isTrue();
    }

    @Test
    void reportsNotConfiguredWithoutDatasourceUrl() {
        DatabaseReadiness readiness =
                new DatabaseReadiness(Optional.empty(), "");

        DatabaseReadiness.Result result = readiness.check();
        assertThat(result.ready()).isTrue();
        assertThat(result.configured()).isFalse();
        assertThat(result.available()).isTrue();
    }
}
