package com.cybnexis.service.api.v1;

import com.cybnexis.service.alert.AlertRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.web.servlet.MockMvc;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"spring.profiles.active=test", "server.port=0"})
@AutoConfigureMockMvc
class ExistingServiceIntegrationTests {

    @Autowired
    private MockMvc mockMvc;

    @SpyBean
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AlertRepository alertRepository;

    @BeforeEach
    void clearDomainData() {
        jdbcTemplate.update("DELETE FROM central_incident_alert_links");
        jdbcTemplate.update("DELETE FROM central_audit_events");
        jdbcTemplate.update("DELETE FROM central_incidents");
        jdbcTemplate.update("DELETE FROM central_alerts");
    }

    @Test
    void incidentCreateAndAuditAreProtectedAndPersisted() throws Exception {
        mockMvc.perform(post("/api/v1/incidents")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .header("X-Correlation-ID", "incident-create-1")
                        .contentType("application/json")
                        .content("""
                                {"title":"Investigate login failures","description":"Repeated failures",
                                 "severity":"HIGH"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", "incident-create-1"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.title").value("Investigate login failures"));

        org.assertj.core.api.Assertions.assertThat(
                        jdbcTemplate.queryForObject(
                                "SELECT count(*) FROM central_audit_events "
                                        + "WHERE action='INCIDENT_CREATED'",
                                Integer.class))
                .isEqualTo(1);
    }

    @Test
    void incidentCreationRequiresAuthenticationAndIncidentWritePermission() throws Exception {
        mockMvc.perform(post("/api/v1/incidents")
                        .contentType("application/json")
                        .content("""
                                {"title":"Unauthorized","severity":"MEDIUM"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/incidents")
                        .with(SecurityMockMvcRequestPostProcessors.user("auditor")
                                .roles("READ_ONLY_AUDITOR"))
                        .contentType("application/json")
                        .content("""
                                {"title":"Forbidden","severity":"MEDIUM"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void incidentValidationAndInvalidStateTransitionReturnSafeErrors() throws Exception {
        mockMvc.perform(post("/api/v1/incidents")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("""
                                {"title":" ","severity":"HIGH"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        jdbcTemplate.update(
                "INSERT INTO central_incidents "
                        + "(title,severity,status) VALUES ('Test','MEDIUM','OPEN')");
        long id = jdbcTemplate.queryForObject(
                "SELECT id FROM central_incidents WHERE title='Test'",
                Long.class);

        mockMvc.perform(patch("/api/v1/incidents/" + id + "/status")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("""
                                {"status":"RESOLVED","resolutionNotes":"Completed"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE"));
    }

    @Test
    void alertStatusUpdateAndAuditAreLeastPrivilegeProtected() throws Exception {
        long alertId = alertRepository.create(
                "192.0.2.10", "Suspicious activity", null, "HIGH", "NEW");

        mockMvc.perform(patch("/api/v1/alerts/" + alertId + "/status")
                        .with(SecurityMockMvcRequestPostProcessors.user("auditor")
                                .roles("READ_ONLY_AUDITOR"))
                        .contentType("application/json")
                        .content("""
                                {"status":"ACKNOWLEDGED"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/v1/alerts/" + alertId + "/status")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .header("X-Correlation-ID", "alert-status-1")
                        .contentType("application/json")
                        .content("""
                                {"status":"ACKNOWLEDGED"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACKNOWLEDGED"));

        mockMvc.perform(get("/api/v1/audit-events")
                        .with(SecurityMockMvcRequestPostProcessors.user("auditor")
                                .roles("READ_ONLY_AUDITOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].action").value("ALERT_STATUS_CHANGED"));
    }

    @Test
    void alertAndIncidentListsRejectForgedOrganizationAndRoleHeaders() throws Exception {
        mockMvc.perform(get("/api/v1/alerts")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .header("X-Organization-ID", "attacker-org")
                        .header("X-Role", "PLATFORM_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());

        mockMvc.perform(get("/api/v1/incidents")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .header("X-Organization-ID", "attacker-org"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
    }

    @Test
    void alertAndIncidentReadEndpointsEnforceExistingReadPermissions() throws Exception {
        long alertId = alertRepository.create(
                "198.51.100.22", "Permission check", null, "MEDIUM", "NEW");
        jdbcTemplate.update(
                "INSERT INTO central_incidents "
                        + "(title,severity,status) "
                        + "VALUES ('Read permission check','MEDIUM','OPEN')");
        long incidentId = jdbcTemplate.queryForObject(
                "SELECT id FROM central_incidents "
                        + "WHERE title='Read permission check'",
                Long.class);

        mockMvc.perform(get("/api/v1/alerts/" + alertId)
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alertId));
        mockMvc.perform(get("/api/v1/incidents/" + incidentId)
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(incidentId));
        mockMvc.perform(get("/api/v1/alerts/" + alertId)
                        .with(SecurityMockMvcRequestPostProcessors.user("guest")
                                .roles("GUEST")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/incidents/" + incidentId)
                        .with(SecurityMockMvcRequestPostProcessors.user("guest")
                                .roles("GUEST")))
                .andExpect(status().isForbidden());
    }

    @Test
    void incidentAlertLinkIsTransactionalAndPreventsDuplicateLinks() throws Exception {
        long alertId = alertRepository.create(
                "198.51.100.20", "Possible scan", null, "MEDIUM", "NEW");
        jdbcTemplate.update(
                "INSERT INTO central_incidents "
                        + "(title,severity,status) VALUES ('Test','MEDIUM','OPEN')");
        long incidentId = jdbcTemplate.queryForObject(
                "SELECT id FROM central_incidents WHERE title='Test'",
                Long.class);

        String body = "{\"alertId\":" + alertId + "}";
        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/alerts")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(incidentId))
                .andExpect(jsonPath("$.linkedAlertIds[0]").value(alertId));

        mockMvc.perform(get("/api/v1/alerts/" + alertId)
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.incidentIds[0]").value(incidentId));

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/alerts")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE"));
    }

    @Test
    void closedAlertCannotBeReopenedByLinkingItToAnIncident() throws Exception {
        long alertId = alertRepository.create(
                "198.51.100.21", "Closed alert", null, "HIGH", "CLOSED");
        jdbcTemplate.update(
                "INSERT INTO central_incidents "
                        + "(title,severity,status) VALUES ('Closed alert link','HIGH','OPEN')");
        long incidentId = jdbcTemplate.queryForObject(
                "SELECT id FROM central_incidents WHERE title='Closed alert link'",
                Long.class);

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/alerts")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("{\"alertId\":" + alertId + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATE"));

        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT status FROM central_alerts WHERE id=?",
                        String.class, alertId))
                .isEqualTo("CLOSED");
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_incident_alert_links "
                                + "WHERE incident_id=? AND alert_id=?",
                        Integer.class, incidentId, alertId))
                .isZero();
    }

    @Test
    void incidentAlertAssociationRollsBackWhenAlertUpdateFails() throws Exception {
        long alertId = alertRepository.create(
                "198.51.100.23", "Rollback check", null, "HIGH", "NEW");
        jdbcTemplate.update(
                "INSERT INTO central_incidents "
                        + "(title,severity,status) VALUES ('Rollback check','HIGH','OPEN')");
        long incidentId = jdbcTemplate.queryForObject(
                "SELECT id FROM central_incidents WHERE title='Rollback check'",
                Long.class);
        AtomicBoolean failAlertUpdate = new AtomicBoolean(true);
        doAnswer(invocation -> {
            String sql = invocation.getArgument(0);
            if (sql.startsWith("UPDATE central_alerts SET status=?")
                    && failAlertUpdate.getAndSet(false)) {
                throw new DataAccessResourceFailureException(
                        "Injected alert status update failure.");
            }
            return invocation.callRealMethod();
        }).when(jdbcTemplate).update(anyString(), any(Object[].class));

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/alerts")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("{\"alertId\":" + alertId + "}"))
                .andExpect(status().isInternalServerError());

        org.assertj.core.api.Assertions.assertThat(failAlertUpdate.get()).isFalse();
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM central_incident_alert_links "
                                + "WHERE incident_id=? AND alert_id=?",
                        Integer.class, incidentId, alertId))
                .isZero();
        org.assertj.core.api.Assertions.assertThat(jdbcTemplate.queryForObject(
                        "SELECT status FROM central_alerts WHERE id=?",
                        String.class, alertId))
                .isEqualTo("NEW");

        mockMvc.perform(post("/api/v1/incidents/" + incidentId + "/alerts")
                        .with(SecurityMockMvcRequestPostProcessors.user("analyst")
                                .roles("SECURITY_ANALYST"))
                        .contentType("application/json")
                        .content("{\"alertId\":" + alertId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.linkedAlertIds[0]").value(alertId));
    }
}
