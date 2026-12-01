package com.cybnexis.service;

import com.cybnexis.model.Incident;
import com.cybnexis.model.User;
import com.cybnexis.model.enums.IncidentStatus;
import com.cybnexis.model.enums.Severity;
import com.cybnexis.repository.IncidentRepository;

import java.sql.SQLException;
import java.util.List;

public class IncidentService {

    private final IncidentRepository repo;

    public IncidentService(IncidentRepository repo) { this.repo = repo; }

    public Incident create(String title, String description, Severity severity, int investigatorId) throws SQLException {
        if (title == null || title.isBlank()) throw new IllegalArgumentException("Incident title is required.");
        if (title.trim().length() > 255) throw new IllegalArgumentException("Incident title must be at most 255 characters.");
        if (description != null && description.length() > 4000) {
            throw new IllegalArgumentException("Incident description must be at most 4000 characters.");
        }
        if (severity == null) throw new IllegalArgumentException("Incident severity is required.");
        if (investigatorId <= 0) throw new IllegalArgumentException("A valid investigator is required.");
        Incident inc = new Incident();
        inc.setTitle(title.trim());
        inc.setDescription(description == null ? null : description.trim());
        inc.setSeverity(severity);
        inc.setStatus(IncidentStatus.OPEN);
        inc.setInvestigatorId(investigatorId);
        repo.save(inc);
        return inc;
    }

    public Incident create(String title, String description, Severity severity,
                           int investigatorId, User performer) throws SQLException {
        requireActiveOperator(performer);
        return create(title, description, severity, investigatorId);
    }

    public void updateStatus(long id, IncidentStatus status, String notes) throws SQLException {
        if (id <= 0) throw new IllegalArgumentException("A valid incident ID is required.");
        if (status == null) throw new IllegalArgumentException("A valid incident status is required.");
        if (notes != null && notes.length() > 4000) {
            throw new IllegalArgumentException("Resolution notes must be at most 4000 characters.");
        }
        Incident inc = repo.findById(id);
        if (inc == null) throw new IllegalArgumentException("Incident does not exist.");
        inc.setStatus(status);
        if (notes != null && !notes.isBlank()) inc.setResolutionNotes(notes);
        repo.update(inc);
    }

    public void updateStatus(long id, IncidentStatus status, String notes, User performer) throws SQLException {
        requireActiveOperator(performer);
        updateStatus(id, status, notes);
    }

    public void update(Incident inc) throws SQLException {
        if (inc == null) throw new IllegalArgumentException("Incident is required.");
        if (inc.getId() <= 0) throw new IllegalArgumentException("A valid incident ID is required.");
        if (inc.getTitle() == null || inc.getTitle().isBlank()) {
            throw new IllegalArgumentException("Incident title is required.");
        }
        if (inc.getTitle().trim().length() > 255) {
            throw new IllegalArgumentException("Incident title must be at most 255 characters.");
        }
        if (inc.getDescription() != null && inc.getDescription().length() > 4000) {
            throw new IllegalArgumentException("Incident description must be at most 4000 characters.");
        }
        if (inc.getSeverity() == null) throw new IllegalArgumentException("Incident severity is required.");
        if (inc.getStatus() == null) throw new IllegalArgumentException("Incident status is required.");
        inc.setTitle(inc.getTitle().trim());
        if (inc.getDescription() != null) inc.setDescription(inc.getDescription().trim());
        repo.update(inc);
    }

    public void linkAlert(long incidentId, long alertId) throws SQLException {
        if (incidentId <= 0) throw new IllegalArgumentException("A valid incident ID is required.");
        if (alertId <= 0) throw new IllegalArgumentException("A valid alert ID is required.");
        repo.linkAlert(incidentId, alertId);
    }

    public void linkAlert(long incidentId, long alertId, User performer) throws SQLException {
        requireActiveOperator(performer);
        linkAlert(incidentId, alertId);
    }

    private void requireActiveOperator(User performer) {
        if (performer == null || !performer.isActive()) {
            throw new SecurityException("An active CYBNEXIS user is required.");
        }
    }

    public List<Incident> getAll() throws SQLException { return repo.findAll(); }
    public Incident getById(long id) throws SQLException { return repo.findById(id); }
    public long countByStatus(IncidentStatus s) throws SQLException { return repo.countByStatus(s); }
}
