package com.cybnexis.repository;

import com.cybnexis.config.DatabaseManager;
import com.cybnexis.model.AuditLog;
import com.cybnexis.model.Alert;
import com.cybnexis.model.Detection;
import com.cybnexis.model.Evidence;
import com.cybnexis.model.Incident;
import com.cybnexis.model.NetworkEvent;
import com.cybnexis.model.User;
import com.cybnexis.model.enums.AlertStatus;
import com.cybnexis.model.enums.IncidentStatus;
import com.cybnexis.model.enums.Protocol;
import com.cybnexis.model.enums.Role;
import com.cybnexis.model.enums.Severity;
import com.cybnexis.util.HashUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public final class RepositoryIntegrationTest {

    private static int assertions;

    private RepositoryIntegrationTest() {}

    public static void runIfConfigured() throws Exception {
        if (!"true".equalsIgnoreCase(System.getenv("CYBNEXIS_RUN_DB_TESTS"))) {
            System.out.println("Repository integration tests skipped (CYBNEXIS_RUN_DB_TESTS is not enabled).");
            return;
        }
        run();
    }

    public static void main(String[] args) throws Exception {
        if (!"true".equalsIgnoreCase(System.getenv("CYBNEXIS_RUN_DB_TESTS"))) {
            throw new IllegalStateException("Set CYBNEXIS_RUN_DB_TESTS=true and use an isolated cybnexis_test database.");
        }
        run();
    }

    private static void run() throws Exception {
        String url = System.getenv("CYBNEXIS_DB_URL");
        if (url == null || !java.net.URI.create(url.substring("jdbc:".length()))
                .getPath().equals("/cybnexis_test")) {
            throw new IllegalStateException("Database integration tests require the cybnexis_test database URL.");
        }

        DatabaseManager database = DatabaseManager.getInstance();
        database.initSchemaIfNeeded();
        UserRepository users = new UserRepository();
        AuditRepository audits = new AuditRepository();
        NetworkEventRepository events = new NetworkEventRepository();
        DetectionRepository detections = new DetectionRepository();
        AlertRepository alerts = new AlertRepository();
        IncidentRepository incidents = new IncidentRepository();
        EvidenceRepository evidence = new EvidenceRepository();
        String username = "it_" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
        String eventIp = "198.51." + (Math.abs(username.hashCode()) % 200 + 1) + ".10";
        try {
            clearTestData(database);
            User user = new User();
            user.setUsername(username);
            user.setPasswordHash(HashUtil.hashPassword("integration-test-passphrase",
                    HashUtil.generateSalt()));
            user.setSalt("");
            user.setRole(Role.ANALYST);
            user.setFullName("Repository Integration Test");
            users.save(user);
            check(user.getId() > 0, "user insert returns generated key");
            check(users.findByUsername(username) != null, "user repository reads inserted record");

            String upgradedHash = HashUtil.hashPassword("new-integration-passphrase",
                    HashUtil.generateSalt());
            users.updatePassword(user.getId(), upgradedHash, "");
            check(upgradedHash.equals(users.findById(user.getId()).getPasswordHash()),
                    "password update persists hash");
            users.updateLastLogin(user.getId());

            AuditLog audit = new AuditLog();
            audit.setUserId(user.getId());
            audit.setUsername(username);
            audit.setAction("INTEGRATION_TEST");
            audit.setTargetType("USER");
            audit.setTargetId(String.valueOf(user.getId()));
            audit.setDetail("Repository integration test");
            audit.setTimestamp(LocalDateTime.now());
            audits.save(audit);
            check(!audits.findByUsername(username).isEmpty(), "audit repository persists and queries audit records");

            NetworkEvent event = new NetworkEvent(eventIp, "203.0.113.20", 49152, 22,
                    Protocol.TCP, "CONNECTION_ATTEMPT", "integration fixture", "MIXED_NORMAL");
            event.setSimulated(true);
            events.save(event);
            check(event.getId() > 0, "network event insert returns generated key");
            check(events.findById(event.getId()) != null, "network event repository reads inserted event");

            Detection detection = new Detection();
            detection.setEventId(event.getId());
            detection.setSourceIp(eventIp);
            detection.setDetectorType(Detection.PORT_SCAN);
            detection.setMatchedSignature("integration-fixture");
            detection.setDescription("Repository integration fixture");
            detection.setSeverity(Severity.HIGH);
            detection.setRawScore(75);
            detections.save(detection);
            check(detection.getId() > 0, "detection insert returns generated key");

            Alert alert = new Alert();
            alert.setDetectionId(detection.getId());
            alert.setSourceIp(eventIp);
            alert.setTitle("Integration test alert");
            alert.setDescription("Repository integration fixture");
            alert.setSeverity(Severity.HIGH);
            alert.setStatus(AlertStatus.NEW);
            alerts.save(alert);
            check(alert.getId() > 0, "alert insert returns generated key");

            Incident incident = new Incident();
            incident.setTitle("Repository integration incident");
            incident.setDescription("Deterministic integration fixture");
            incident.setSeverity(Severity.HIGH);
            incident.setStatus(IncidentStatus.OPEN);
            incident.setInvestigatorId(user.getId());
            incidents.save(incident);
            check(incident.getId() > 0, "incident insert returns generated key");
            incidents.linkAlert(incident.getId(), alert.getId());
            check(alerts.findBySourceIp(eventIp).size() == 1,
                    "alert remains queryable after incident relationship");

            Evidence evidenceRecord = new Evidence();
            evidenceRecord.setIncidentId(incident.getId());
            evidenceRecord.setTitle("Repository integration evidence");
            evidenceRecord.setDescription("Database registration fixture");
            evidenceRecord.setSourceEventId(event.getId());
            evidenceRecord.setFilePath("test-fixture-no-real-file.txt");
            evidenceRecord.setSha256Hash("0000000000000000000000000000000000000000000000000000000000000000");
            evidenceRecord.setCollectedBy(user.getId());
            evidence.save(evidenceRecord);
            check(evidenceRecord.getId() > 0, "evidence insert returns generated key");
            check(!evidence.findByIncident(incident.getId()).isEmpty(),
                    "evidence repository reads records by incident");

            incident.setStatus(IncidentStatus.RESOLVED);
            incident.setResolutionNotes("Repository integration resolution");
            incidents.update(incident);
            check(incidents.findById(incident.getId()).getStatus() == IncidentStatus.RESOLVED,
                    "incident status update persists");

            User duplicate = new User();
            duplicate.setUsername(username);
            duplicate.setPasswordHash(HashUtil.hashPassword("duplicate-passphrase".toCharArray()));
            duplicate.setSalt("");
            duplicate.setRole(Role.ANALYST);
            duplicate.setActive(true);
            expect(SQLException.class,
                    () -> users.save(duplicate),
                    "duplicate username violates database uniqueness");

            testTransactionRollback(database);
            testConcurrentInitialAdmin(database);

            System.out.println("Repository integration tests passed (" + assertions + " assertions).");
        } finally {
            clearTestData(database);
        }
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }

    private static void expect(Class<? extends Throwable> expected, ThrowingAction action, String message)
            throws Exception {
        assertions++;
        try {
            action.run();
        } catch (Throwable actual) {
            if (expected.isInstance(actual)) return;
            throw new AssertionError(message + ": expected " + expected.getSimpleName()
                    + ", got " + actual.getClass().getSimpleName(), actual);
        }
        throw new AssertionError(message + ": no exception thrown");
    }

    private static void testTransactionRollback(DatabaseManager database) throws Exception {
        Connection connection = database.getConnection();
        String rollbackUsername = "rollback_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        try {
            connection.setAutoCommit(false);
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO users (username,password_hash,salt,role,active) VALUES (?,?,?,?,1)")) {
                ps.setString(1, rollbackUsername);
                ps.setString(2, "rollback-hash");
                ps.setString(3, "");
                ps.setString(4, Role.ANALYST.name());
                ps.executeUpdate();
            }
            connection.rollback();
            connection.setAutoCommit(true);
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT id FROM users WHERE username=?")) {
                ps.setString(1, rollbackUsername);
                try (java.sql.ResultSet rs = ps.executeQuery()) {
                    check(!rs.next(), "explicit transaction rollback leaves no user record");
                }
            }
        } finally {
            try {
                connection.setAutoCommit(true);
            } finally {
                database.releaseConnection(connection);
            }
        }
    }

    private static void testConcurrentInitialAdmin(DatabaseManager database) throws Exception {
        clearTestData(database);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();
        UserRepository users = new UserRepository();

        Runnable attempt = () -> {
            try {
                start.await();
                User admin = new User();
                admin.setUsername("initial_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12));
                admin.setPasswordHash(HashUtil.hashPassword("concurrent initial administrator passphrase".toCharArray()));
                admin.setSalt("");
                admin.setRole(Role.ADMIN);
                admin.setFullName("Concurrent Initial Administrator");
                admin.setActive(true);
                users.createInitialAdmin(admin);
                successes.incrementAndGet();
            } catch (Throwable ex) {
                failures.incrementAndGet();
            }
        };

        Thread first = new Thread(attempt);
        Thread second = new Thread(attempt);
        first.start();
        second.start();
        start.countDown();
        first.join(10000);
        second.join(10000);
        check(successes.get() == 1, "concurrent initial administrator setup has exactly one success");
        check(failures.get() == 1, "concurrent initial administrator setup rejects the duplicate attempt");
    }

    private static void clearTestData(DatabaseManager database) throws SQLException {
        Connection connection = database.getConnection();
        try {
            connection.setAutoCommit(false);
            String[] statements = {
                    "DELETE FROM evidence",
                    "DELETE FROM incident_alerts",
                    "DELETE FROM alerts",
                    "DELETE FROM threat_scores",
                    "DELETE FROM detections",
                    "DELETE FROM network_events",
                    "DELETE FROM incidents",
                    "DELETE FROM blocklist_history",
                    "DELETE FROM blocklist",
                    "DELETE FROM ip_records",
                    "DELETE FROM audit_logs",
                    "DELETE FROM users"
            };
            for (String sql : statements) {
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.executeUpdate();
                }
            }
            connection.commit();
        } catch (SQLException ex) {
            connection.rollback();
            throw ex;
        } finally {
            try {
                connection.setAutoCommit(true);
            } finally {
                database.releaseConnection(connection);
            }
        }
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws Exception;
    }
}
