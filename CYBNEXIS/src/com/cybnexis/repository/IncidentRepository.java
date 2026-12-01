package com.cybnexis.repository;

import com.cybnexis.config.DatabaseManager;
import com.cybnexis.model.Incident;
import com.cybnexis.model.enums.IncidentStatus;
import com.cybnexis.model.enums.Severity;
import com.cybnexis.util.DateUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class IncidentRepository {
    private DatabaseManager database;

    private DatabaseManager database() {
        if (database == null) database = DatabaseManager.getInstance();
        return database;
    }

    public long save(Incident inc) throws SQLException {
        String sql = "INSERT INTO incidents (title,description,severity,status,investigator_id,created_at,updated_at) VALUES (?,?,?,?,?,?,?)";
        Connection conn = database().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, inc.getTitle());
            ps.setString(2, inc.getDescription());
            ps.setString(3, inc.getSeverity().name());
            ps.setString(4, inc.getStatus().name());
            if (inc.getInvestigatorId() != null) ps.setInt(5, inc.getInvestigatorId()); else ps.setNull(5, Types.INTEGER);
            ps.setTimestamp(6, DateUtil.toTimestamp(inc.getCreatedAt()));
            ps.setTimestamp(7, DateUtil.toTimestamp(inc.getUpdatedAt()));
            ps.executeUpdate();
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) { long id = rs.getLong(1); inc.setId(id); return id; }
                throw new SQLException("Incident insert did not return an ID.");
            }
        } finally { database().releaseConnection(conn); }
    }

    public void update(Incident inc) throws SQLException {
        String sql = "UPDATE incidents SET title=?,description=?,severity=?,status=?,investigator_id=?,resolution_notes=?,updated_at=NOW() WHERE id=?";
        Connection conn = database().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, inc.getTitle());
            ps.setString(2, inc.getDescription());
            ps.setString(3, inc.getSeverity().name());
            ps.setString(4, inc.getStatus().name());
            if (inc.getInvestigatorId() != null) ps.setInt(5, inc.getInvestigatorId()); else ps.setNull(5, Types.INTEGER);
            ps.setString(6, inc.getResolutionNotes());
            ps.setLong(7, inc.getId());
            if (ps.executeUpdate() != 1) throw new SQLException("Incident update affected no row.");
        } finally { database().releaseConnection(conn); }
    }

    public List<Incident> findAll() throws SQLException {
        Connection conn = database().getConnection();
        try (Statement st = conn.createStatement()) {
            return map(st.executeQuery("SELECT * FROM incidents ORDER BY created_at DESC"));
        } finally { database().releaseConnection(conn); }
    }

    public Incident findById(long id) throws SQLException {
        String sql = "SELECT * FROM incidents WHERE id=?";
        Connection conn = database().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id); List<Incident> l = map(ps.executeQuery()); return l.isEmpty() ? null : l.get(0);
        } finally { database().releaseConnection(conn); }
    }

    public void linkAlert(long incidentId, long alertId) throws SQLException {
        String sql = "INSERT IGNORE INTO incident_alerts (incident_id,alert_id) "
                + "SELECT ?,? FROM incidents i JOIN alerts a ON a.id=? WHERE i.id=?";
        Connection conn = database().getConnection();
        try {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setLong(1, incidentId);
                ps.setLong(2, alertId);
                ps.setLong(3, alertId);
                ps.setLong(4, incidentId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM incident_alerts WHERE incident_id=? AND alert_id=?")) {
                ps.setLong(1, incidentId);
                ps.setLong(2, alertId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next() || rs.getInt(1) != 1) {
                        throw new SQLException("Incident and alert could not be linked.");
                    }
                }
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE alerts SET status='LINKED', updated_at=NOW() WHERE id=?")) {
                ps.setLong(1, alertId);
                if (ps.executeUpdate() != 1) {
                    throw new SQLException("Alert status update failed while linking the incident.");
                }
            }
            conn.commit();
        } catch (SQLException ex) {
            try {
                conn.rollback();
            } catch (SQLException rollbackException) {
                ex.addSuppressed(rollbackException);
            }
            throw ex;
        } finally {
            try {
                conn.setAutoCommit(true);
            } catch (SQLException ex) {
                throw ex;
            } finally {
                database().releaseConnection(conn);
            }
        }
    }

    public long countByStatus(IncidentStatus status) throws SQLException {
        String sql = "SELECT COUNT(*) FROM incidents WHERE status=?";
        Connection conn = database().getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, status.name()); ResultSet rs = ps.executeQuery(); rs.next(); return rs.getLong(1);
        } finally { database().releaseConnection(conn); }
    }

    private List<Incident> map(ResultSet rs) throws SQLException {
        List<Incident> list = new ArrayList<>();
        while (rs.next()) {
            Incident i = new Incident();
            i.setId(rs.getLong("id"));
            i.setTitle(rs.getString("title"));
            i.setDescription(rs.getString("description"));
            try { i.setSeverity(Severity.valueOf(rs.getString("severity"))); } catch (Exception e) { i.setSeverity(Severity.MEDIUM); }
            try { i.setStatus(IncidentStatus.valueOf(rs.getString("status"))); } catch (Exception e) { i.setStatus(IncidentStatus.OPEN); }
            int inv = rs.getInt("investigator_id"); if (!rs.wasNull()) i.setInvestigatorId(inv);
            i.setResolutionNotes(rs.getString("resolution_notes"));
            i.setCreatedAt(DateUtil.fromTimestamp(rs.getTimestamp("created_at")));
            i.setUpdatedAt(DateUtil.fromTimestamp(rs.getTimestamp("updated_at")));
            list.add(i);
        }
        return list;
    }
}
