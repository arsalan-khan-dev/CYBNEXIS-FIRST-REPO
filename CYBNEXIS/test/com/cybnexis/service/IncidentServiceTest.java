package com.cybnexis.service;

import com.cybnexis.model.Incident;
import com.cybnexis.model.User;
import com.cybnexis.model.enums.IncidentStatus;
import com.cybnexis.model.enums.Role;
import com.cybnexis.model.enums.Severity;
import com.cybnexis.repository.IncidentRepository;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class IncidentServiceTest {

    private static int assertions;

    private IncidentServiceTest() {}

    public static void main(String[] args) throws Exception {
        run();
    }

    public static void run() throws Exception {
        assertions = 0;
        FakeIncidentRepository repo = new FakeIncidentRepository();
        IncidentService service = new IncidentService(repo);

        expectIllegalArgument(() -> service.create("", "description", Severity.HIGH, 7),
                "blank incident title");
        expectIllegalArgument(() -> service.create("A", "description", Severity.HIGH, 0),
                "missing investigator");
        expectIllegalArgument(() -> service.create("A", "x".repeat(4001), Severity.HIGH, 7),
                "oversized incident description");

        Incident created = service.create("  Test incident  ", " Details ", Severity.HIGH, 7);
        check(created.getId() == 42, "repository assigns incident ID");
        check("Test incident".equals(created.getTitle()), "incident title is trimmed");
        check("Details".equals(created.getDescription()), "incident description is trimmed");
        check(repo.saved.size() == 1, "valid incident is saved");

        repo.byId = created;
        User active = new User();
        active.setId(7);
        active.setUsername("analyst");
        active.setRole(Role.ANALYST);
        active.setActive(true);
        expectIllegalArgument(() -> service.updateStatus(0, IncidentStatus.RESOLVED, null, active),
                "invalid incident ID");
        expectIllegalArgument(() -> service.updateStatus(created.getId(), null, null, active),
                "missing incident status");
        expectIllegalArgument(() -> service.updateStatus(created.getId(), IncidentStatus.RESOLVED,
                "n".repeat(4001), active), "oversized resolution notes");
        expectSecurity(() -> service.updateStatus(created.getId(), IncidentStatus.INVESTIGATING,
                null), "status changes require an actor");
        expectIllegalState(() -> service.updateStatus(created.getId(), IncidentStatus.RESOLVED,
                "Confirmed", active), "OPEN cannot transition directly to RESOLVED");

        service.updateStatus(created.getId(), IncidentStatus.INVESTIGATING, null, active);
        check(created.getStatus() == IncidentStatus.INVESTIGATING,
                "valid OPEN to INVESTIGATING transition is applied");
        service.updateStatus(created.getId(), IncidentStatus.RESOLVED, "Confirmed", active);
        check(created.getStatus() == IncidentStatus.RESOLVED, "incident status is updated");
        check("Confirmed".equals(created.getResolutionNotes()), "resolution notes are updated");
        check(repo.lastTransitionActor == active, "transition records the acting user");
        check(repo.lastTransitionActor.getId() == 7
                        && "analyst".equals(repo.lastTransitionActor.getUsername()),
                "transition actor identity is preserved");
        check(repo.transitionCount == 2, "invalid transitions are not persisted");
        service.updateStatus(created.getId(), IncidentStatus.CLOSED, "Closed after review", active);
        expectIllegalState(() -> service.updateStatus(created.getId(), IncidentStatus.OPEN,
                null, active), "CLOSED incidents cannot be reopened");
        check(repo.transitionCount == 3, "valid close transition is persisted");
        expectIllegalArgument(() -> service.updateStatus(created.getId(), IncidentStatus.RESOLVED,
                " ", active), "resolution requires notes");

        expectSecurity(() -> service.linkAlert(42, 5),
                "alert links require an actor");
        expectIllegalArgument(() -> service.linkAlert(0, 5, active), "invalid incident ID in link");
        expectIllegalArgument(() -> service.linkAlert(42, 0, active), "invalid alert ID in link");
        service.linkAlert(42, 5, active);
        check(repo.lastIncidentLink == 42 && repo.lastAlertLink == 5,
                "valid incident and alert IDs reach repository");

        User inactive = new User();
        inactive.setId(99);
        inactive.setActive(false);
        expectSecurity(() -> service.create("Authorized", "Details", Severity.MEDIUM, 7, inactive),
                "inactive user cannot create incidents");
        expectSecurity(() -> service.updateStatus(created.getId(), IncidentStatus.CLOSED,
                "Review complete", inactive), "inactive user cannot change incident status");
        expectSecurity(() -> service.linkAlert(42, 5, null),
                "missing user cannot link incidents");
        service.create("Authorized", "Details", Severity.MEDIUM, 7, active);
        check(repo.saved.size() == 2, "active user can create incident");

        User roleless = new User();
        roleless.setId(10);
        roleless.setUsername("roleless");
        roleless.setRole(null);
        roleless.setActive(true);
        expectSecurity(() -> service.updateStatus(created.getId(), IncidentStatus.CLOSED,
                "Review complete", roleless), "users without an authorized role cannot transition incidents");

        Incident invalidUpdate = new Incident();
        invalidUpdate.setId(42);
        invalidUpdate.setTitle("");
        invalidUpdate.setSeverity(Severity.LOW);
        invalidUpdate.setStatus(IncidentStatus.OPEN);
        expectIllegalArgument(() -> service.update(invalidUpdate), "blank title in incident update");
        Incident statusBypass = new Incident();
        statusBypass.setId(42);
        statusBypass.setTitle("Status bypass");
        statusBypass.setSeverity(Severity.LOW);
        statusBypass.setStatus(IncidentStatus.CLOSED);
        expectIllegalArgument(() -> service.update(statusBypass),
                "generic incident update cannot bypass status transition audit");

        System.out.println("Incident service tests passed (" + assertions + " assertions).");
    }

    private static void expectIllegalArgument(ThrowingAction action, String message) {
        assertions++;
        try {
            action.run();
            throw new AssertionError(message);
        } catch (IllegalArgumentException expected) {
            // expected
        } catch (Exception ex) {
            throw new AssertionError(message, ex);
        }
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }

    private static void expectSecurity(ThrowingAction action, String message) {
        assertions++;
        try {
            action.run();
            throw new AssertionError(message);
        } catch (SecurityException expected) {
            // expected
        } catch (Exception ex) {
            throw new AssertionError(message, ex);
        }
    }

    private static void expectIllegalState(ThrowingAction action, String message) {
        assertions++;
        try {
            action.run();
            throw new AssertionError(message);
        } catch (IllegalStateException expected) {
            // expected
        } catch (Exception ex) {
            throw new AssertionError(message, ex);
        }
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws Exception;
    }

    private static final class FakeIncidentRepository extends IncidentRepository {
        private final List<Incident> saved = new ArrayList<>();
        private Incident byId;
        private long lastIncidentLink;
        private long lastAlertLink;
        private int transitionCount;
        private User lastTransitionActor;

        @Override
        public long save(Incident incident) {
            incident.setId(42);
            saved.add(incident);
            byId = incident;
            return 42;
        }

        @Override
        public void update(Incident incident) {
            byId = incident;
        }

        @Override
        public void transitionStatus(long incidentId, IncidentStatus expectedStatus,
                                     IncidentStatus targetStatus, String notes, User performer) {
            if (byId == null || byId.getId() != incidentId
                    || byId.getStatus() != expectedStatus) {
                throw new IllegalStateException("Status changed concurrently.");
            }
            byId.setStatus(targetStatus);
            if (notes != null) byId.setResolutionNotes(notes);
            transitionCount++;
            lastTransitionActor = performer;
        }

        @Override
        public Incident findById(long id) {
            return byId;
        }

        @Override
        public void linkAlert(long incidentId, long alertId) {
            lastIncidentLink = incidentId;
            lastAlertLink = alertId;
        }
    }
}
