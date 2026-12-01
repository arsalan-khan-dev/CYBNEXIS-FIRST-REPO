package com.cybnexis.integration;

import com.cybnexis.integration.dto.CentralAlertDto;
import com.cybnexis.integration.dto.CentralAuditDto;
import com.cybnexis.integration.dto.CentralEventDto;
import com.cybnexis.integration.dto.CentralIncidentDto;
import com.cybnexis.integration.dto.CentralProvenance;
import com.cybnexis.integration.dto.CentralSubjectIdentity;
import com.cybnexis.model.Alert;
import com.cybnexis.model.AuditLog;
import com.cybnexis.model.Incident;
import com.cybnexis.model.NetworkEvent;
import com.cybnexis.model.enums.AlertStatus;
import com.cybnexis.model.enums.IncidentStatus;
import com.cybnexis.model.enums.Protocol;
import com.cybnexis.model.enums.Severity;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

public final class CentralDomainAdapter {

    private CentralDomainAdapter() {}

    public static Incident toLegacyIncident(CentralIncidentDto dto) {
        if (dto == null || dto.id() == null || dto.id() <= 0) return null;
        Incident incident = new Incident();
        incident.setId(dto.id());
        incident.setTitle(nullableTrim(dto.title()));
        incident.setDescription(nullableTrim(dto.description()));
        incident.setSeverity(mapIncidentSeverity(dto.severity()));
        incident.setStatus(mapIncidentStatus(dto.status()));
        incident.setResolutionNotes(nullableTrim(dto.resolutionNotes()));
        incident.setInvestigatorId(null);
        incident.setCreatedAt(timestamp(dto.createdAt()));
        incident.setUpdatedAt(timestamp(dto.updatedAt()));
        return incident;
    }

    public static CentralSubjectIdentity toSubjectIdentity(CentralIncidentDto dto) {
        return dto == null
                ? null : CentralSubjectIdentity.fromNullable(dto.investigatorSubject());
    }

    public static Alert toLegacyAlert(CentralAlertDto dto) {
        if (dto == null || dto.id() == null || dto.id() <= 0) return null;
        Alert alert = new Alert();
        alert.setId(dto.id());
        alert.setDetectionId(dto.detectionId() == null ? 0 : dto.detectionId());
        alert.setSourceIp(nullableTrim(dto.sourceIp()));
        alert.setTitle(nullableTrim(dto.title()));
        alert.setDescription(nullableTrim(dto.description()));
        alert.setSeverity(mapAlertSeverity(dto.severity()));
        alert.setStatus(mapAlertStatus(dto.status()));
        alert.setAssignedTo(null);
        alert.setCreatedAt(timestamp(dto.createdAt()));
        alert.setUpdatedAt(timestamp(dto.updatedAt()));
        return alert;
    }

    public static CentralNetworkEvent toCentralNetworkEvent(CentralEventDto dto) {
        if (dto == null || dto.id() == null || dto.id() <= 0) return null;
        CentralProvenance provenance = mapProvenance(
                dto.provenance(), dto.simulationOrigin());
        LocalDateTime timestamp = timestamp(
                dto.normalizedAt() != null ? dto.normalizedAt() :
                        dto.occurredAt() != null ? dto.occurredAt() : dto.receivedAt());
        NetworkEvent event = new NetworkEvent();
        event.setId(dto.id());
        event.setSourceIp(nullableTrim(dto.sourceAddress()));
        event.setDestIp(nullableTrim(dto.destinationAddress()));
        event.setSourcePort(dto.sourcePort() == null ? 0 : dto.sourcePort());
        event.setDestPort(dto.destinationPort() == null ? 0 : dto.destinationPort());
        event.setProtocol(mapProtocol(dto.protocol()));
        event.setEventType(nullableTrim(dto.eventType()));
        event.setRequestDetail(nullableTrim(dto.correlationId()));
        event.setScenarioName(provenance == CentralProvenance.SIMULATION
                ? "CENTRAL_SIMULATION"
                : provenance == CentralProvenance.REAL
                        ? "CENTRAL_REAL" : "CENTRAL_UNKNOWN");
        event.setSimulated(provenance == CentralProvenance.SIMULATION);
        event.setTimestamp(timestamp);
        return new CentralNetworkEvent(event, provenance,
                nullableTrim(dto.eventId()),
                nullableTrim(dto.deploymentId()),
                dto.packetCount(),
                dto.byteCount(),
                nullableTrim(dto.status()),
                nullableTrim(dto.correlationId()));
    }

    public static AuditLog toLegacyAudit(CentralAuditDto dto) {
        if (dto == null || dto.id() == null || dto.id() <= 0) return null;
        AuditLog audit = new AuditLog();
        audit.setId(dto.id());
        audit.setUserId(null);
        audit.setUsername(nullableTrim(dto.actorName()) != null
                ? dto.actorName().trim()
                : nullableTrim(dto.actorSubject()) != null
                        ? dto.actorSubject().trim() : "UNKNOWN");
        audit.setAction(nullableTrim(dto.action()));
        audit.setTargetType(nullableTrim(dto.targetType()));
        audit.setTargetId(nullableTrim(dto.targetId()));
        audit.setDetail(nullableTrim(dto.detail()));
        audit.setIpAddress(null);
        audit.setTimestamp(timestamp(dto.occurredAt()));
        return audit;
    }

    public static Severity mapIncidentSeverity(String value) {
        return mapSeverity(value, Severity.MEDIUM);
    }

    public static Severity mapAlertSeverity(String value) {
        return mapSeverity(value, Severity.LOW);
    }

    private static Severity mapSeverity(String value, Severity fallback) {
        if (value == null) return fallback;
        try {
            return Severity.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    public static IncidentStatus mapIncidentStatus(String value) {
        if (value == null) return IncidentStatus.OPEN;
        try {
            return IncidentStatus.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return IncidentStatus.OPEN;
        }
    }

    public static AlertStatus mapAlertStatus(String value) {
        if (value == null) return AlertStatus.NEW;
        try {
            return AlertStatus.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return AlertStatus.NEW;
        }
    }

    public static Protocol mapProtocol(String value) {
        if (value == null) return Protocol.OTHER;
        try {
            return Protocol.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return Protocol.OTHER;
        }
    }

    public static CentralProvenance mapProvenance(Boolean simulationOrigin) {
        if (simulationOrigin == null) return CentralProvenance.UNKNOWN;
        return simulationOrigin
                ? CentralProvenance.SIMULATION : CentralProvenance.UNKNOWN;
    }

    public static CentralProvenance mapProvenance(
            String provenance, Boolean simulationOrigin) {
        if (provenance != null) {
            try {
                return CentralProvenance.valueOf(
                        provenance.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {
                return CentralProvenance.UNKNOWN;
            }
        }
        return mapProvenance(simulationOrigin);
    }

    public static LocalDateTime timestamp(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            Instant instant = Instant.parse(value.trim());
            return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
        } catch (RuntimeException ex) {
            try {
                return LocalDateTime.parse(value.trim());
            } catch (RuntimeException ignored) {
                return null;
            }
        }
    }

    private static String nullableTrim(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
