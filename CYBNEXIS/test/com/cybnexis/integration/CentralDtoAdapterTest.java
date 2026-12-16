package com.cybnexis.integration;

import com.cybnexis.integration.dto.CentralAlertDto;
import com.cybnexis.integration.dto.CentralAuditDto;
import com.cybnexis.integration.dto.CentralEventDto;
import com.cybnexis.integration.dto.CentralIncidentDto;
import com.cybnexis.integration.dto.CentralPageDto;
import com.cybnexis.integration.dto.CentralProvenance;
import com.cybnexis.integration.dto.CentralSubjectIdentity;
import com.cybnexis.integration.json.JsonObject;
import com.cybnexis.integration.json.JsonParser;
import com.cybnexis.model.Alert;
import com.cybnexis.model.AuditLog;
import com.cybnexis.model.Incident;
import com.cybnexis.model.enums.AlertStatus;
import com.cybnexis.model.enums.IncidentStatus;
import com.cybnexis.model.enums.Protocol;
import com.cybnexis.model.enums.Severity;

public final class CentralDtoAdapterTest {

    private CentralDtoAdapterTest() {}

    public static void main(String[] args) throws Exception {
        testIncidentDtoAndDomainMapping();
        testAlertUnknownAndNullFields();
        testEventProvenanceAndTimestamp();
        testProtocolContextCompatibilityAndValidation();
        testAuditOpaqueIdentity();
        testPagination();
        testInvalidIdentifiers();
        testErrorMapping();
        testLegacyModelCompatibility();
        testHostTcpConnSummaryExtractionAndFallbacks();
        System.out.println("Desktop central DTO adapter tests passed.");
    }

    private static void testIncidentDtoAndDomainMapping() throws Exception {
        JsonObject json = JsonParser.parseObject("""
                {"id":42,"title":"Central incident","description":"Test",
                 "severity":"HIGH","status":"INVESTIGATING",
                 "investigatorSubject":"sub-opaque-123",
                 "resolutionNotes":null,"createdAt":"2026-11-22T12:00:00Z",
                 "updatedAt":"2026-11-22T12:30:00Z",
                 "linkedAlertIds":[7,8]}
                """);
        CentralIncidentDto dto = CentralIncidentDto.from(json);
        Incident incident = CentralDomainAdapter.toLegacyIncident(dto);
        if (incident == null || incident.getId() != 42
                || incident.getSeverity() != Severity.HIGH
                || incident.getStatus() != IncidentStatus.INVESTIGATING
                || incident.getInvestigatorId() != null
                || !dto.linkedAlertIds().equals(java.util.List.of(7L, 8L))) {
            throw new AssertionError("Central incident mapping failed.");
        }
        CentralSubjectIdentity subject =
                CentralDomainAdapter.toSubjectIdentity(dto);
        if (!"sub-opaque-123".equals(subject.subject())) {
            throw new AssertionError("Opaque subject identity was lost.");
        }
    }

    private static void testAlertUnknownAndNullFields() throws Exception {
        JsonObject json = JsonParser.parseObject("""
                {"id":7,"detectionId":null,"sourceIp":null,"title":"Unknown",
                 "description":null,"severity":"UNKNOWN_LEVEL","status":"UNKNOWN_STATUS",
                 "createdAt":"not-a-timestamp","updatedAt":null,
                 "eventRecordId":81,"eventId":"source-event-1",
                 "provenance":"SIMULATION","incidentIds":[42]}
                """);
        CentralAlertDto dto = CentralAlertDto.from(json);
        Alert alert = CentralDomainAdapter.toLegacyAlert(dto);
        if (alert == null || alert.getId() != 7
                || alert.getSeverity() != Severity.LOW
                || alert.getStatus() != AlertStatus.NEW
                || alert.getCreatedAt() != null
                || alert.getUpdatedAt() != null
                || dto.eventRecordId() != 81
                || !"source-event-1".equals(dto.eventId())
                || !"SIMULATION".equals(dto.provenance())
                || !dto.incidentIds().equals(java.util.List.of(42L))) {
            throw new AssertionError("Unknown/null alert fields were not handled safely.");
        }
    }

    private static void testEventProvenanceAndTimestamp() throws Exception {
        CentralEventDto simulation = CentralEventDto.from(
                JsonParser.parseObject("""
                        {"id":1,"deploymentId":"local-dev","eventId":"e1",
                         "sourceKind":"NETWORK_FLOW","eventType":"NORMAL_TRAFFIC",
                         "sourceAddress":"10.0.0.5","destinationAddress":"10.0.0.1",
                         "sourcePort":49152,"destinationPort":443,"protocol":"TCP",
                         "packetCount":1,"byteCount":128,
                         "occurredAt":"2026-11-22T12:00:00Z",
                         "receivedAt":"2026-11-22T12:00:01Z",
                         "normalizedAt":"2026-11-22T12:00:02Z",
                         "status":"PROCESSED","simulationOrigin":true,
                         "correlationId":"test-correlation"}
                        """));
        CentralNetworkEvent simulated =
                CentralDomainAdapter.toCentralNetworkEvent(simulation);
        if (simulated == null
                || simulated.provenance() != CentralProvenance.SIMULATION
                || !simulated.legacyView().isSimulated()
                || simulated.legacyView().getProtocol() != Protocol.TCP
                || simulated.legacyView().getTimestamp() == null) {
            throw new AssertionError("Simulation event mapping failed.");
        }

        CentralEventDto unknown = CentralEventDto.from(
                JsonParser.parseObject("""
                        {"id":2,"sourceKind":"SYSLOG","eventType":"SECURITY_LOG",
                         "simulationOrigin":null,"occurredAt":"invalid"}
                        """));
        CentralNetworkEvent unknownMapped =
                CentralDomainAdapter.toCentralNetworkEvent(unknown);
        if (unknownMapped == null
                || unknownMapped.provenance() != CentralProvenance.UNKNOWN
                || unknownMapped.legacyView().getTimestamp() != null) {
            throw new AssertionError("Unknown provenance must remain explicit.");
        }
    }

    private static void testAuditOpaqueIdentity() throws Exception {
        JsonObject json = JsonParser.parseObject("""
                {"id":9,"deploymentId":"local-dev","actorSubject":"sub-opaque",
                 "actorName":"analyst@example.org","action":"INCIDENT_CREATED",
                 "targetType":"INCIDENT","targetId":"42","detail":"Created",
                 "correlationId":"corr-1","occurredAt":"2026-11-22T12:00:00Z"}
                """);
        AuditLog audit = CentralDomainAdapter.toLegacyAudit(
                CentralAuditDto.from(json));
        if (audit == null || audit.getUserId() != null
                || !"analyst@example.org".equals(audit.getUsername())
                || audit.getTimestamp() == null) {
            throw new AssertionError("Opaque audit identity mapping failed.");
        }
    }

    private static void testProtocolContextCompatibilityAndValidation()
            throws Exception {
        CentralEventDto ipfix = CentralEventDto.from(JsonParser.parseObject("""
                    {"id":20,"sourceKind":"NETWORK_FLOW","eventType":"IPFIX_FLOW",
                     "provenance":"REAL","protocolContext":{
                       "protocol":"IPFIX","exporterIdentity":"edge-ipfix",
                       "exporterAddress":"192.0.2.1","observationDomainId":91,
                       "exporterSequence":17,"exportMetadata":{"sequenceNumber":"17"}}}
                    """));
        if (!(ipfix.protocolContext()
                instanceof com.cybnexis.integration.dto.CentralProtocolContextDto.Ipfix context)
                || context.observationDomainId() != 91
                || !"17".equals(context.exportMetadata().get("sequenceNumber"))
                || CentralDomainAdapter.toCentralNetworkEvent(ipfix).provenance()
                        != CentralProvenance.REAL) {
            throw new AssertionError("IPFIX context or REAL provenance was lost.");
        }

        CentralEventDto mismatch = CentralEventDto.from(JsonParser.parseObject("""
                    {"id":21,"sourceKind":"SYSLOG","eventType":"SYSLOG_RFC5424",
                     "protocolContext":{"protocol":"IPFIX","exporterIdentity":"wrong"}}
                    """));
        if (mismatch.protocolContext() != null) {
            throw new AssertionError("Mismatched protocol context was accepted.");
        }

        CentralEventDto netflow = CentralEventDto.from(JsonParser.parseObject("""
                {"id":24,"sourceKind":"NETWORK_FLOW","eventType":"NETFLOW_V9_FLOW",
                 "protocolContext":{"protocol":"NETFLOW_V9","sourceId":44,
                   "exportMetadata":{"sysUptimeMillis":"1200"}}}
                """));
        if (!(netflow.protocolContext()
                instanceof com.cybnexis.integration.dto.CentralProtocolContextDto.NetflowV9 flow)
                || flow.sourceId() != 44
                || !"1200".equals(flow.exportMetadata().get("sysUptimeMillis"))) {
            throw new AssertionError("NetFlow v9 context was not parsed.");
        }

        CentralEventDto legacy = CentralEventDto.from(JsonParser.parseObject("""
                    {"id":22,"sourceKind":"NETWORK_FLOW","eventType":"LEGACY_FLOW",
                     "simulationOrigin":null}
                    """));
        if (legacy.protocolContext() != null || legacy.detectionDetailsAvailable()
                || CentralDomainAdapter.toCentralNetworkEvent(legacy).provenance()
                        != CentralProvenance.UNKNOWN) {
            throw new AssertionError("Legacy response compatibility or UNKNOWN provenance failed.");
        }

        CentralEventDto syslog = CentralEventDto.from(JsonParser.parseObject("""
                    {"id":23,"sourceKind":"SYSLOG","eventType":"SYSLOG_RFC5424",
                     "protocolContext":{"protocol":"SYSLOG_RFC5424",
                       "originalMessage":"a long message","facility":"AUTH",
                       "protocolSeverity":"NOTICE","hostname":"host-1",
                       "structuredData":"[meta x=\\"y\\"]"}}
                    """));
        if (!(syslog.protocolContext()
                instanceof com.cybnexis.integration.dto.CentralProtocolContextDto.Syslog
                syslogContext)
                || !"NOTICE".equals(syslogContext.protocolSeverity())
                || !"[meta x=\"y\"]".equals(syslogContext.structuredData())) {
            throw new AssertionError("Syslog protocol-specific values were not parsed.");
        }

        CentralEventDto withDetection = CentralEventDto.from(JsonParser.parseObject("""
                {"id":25,"sourceKind":"NETWORK_FLOW","eventType":"LEGACY_FLOW",
                 "detections":[{"ruleCode":"RULE-1","severity":"HIGH","score":0.8}]}
                """));
        if (!withDetection.detectionDetailsAvailable()
                || withDetection.detections().size() != 1
                || !"RULE-1".equals(withDetection.detections().get(0).ruleCode())) {
            throw new AssertionError("Detection metadata was not read from the authorized response.");
        }
    }

    private static void testPagination() throws Exception {
        JsonObject page = JsonParser.parseObject("""
                {"items":[
                  {"id":1,"title":"One","severity":"LOW","status":"OPEN"},
                  {"id":0,"title":"Invalid"},
                  "not-an-object"
                ],"nextCursor":123}
                """);
        CentralPageDto<CentralIncidentDto> incidents =
                CentralPageDto.incidents(page);
        if (incidents.nextCursor() != 123
                || incidents.items().size() != 1
                || incidents.items().get(0).id() != 1) {
            throw new AssertionError("Pagination or malformed page items failed.");
        }
    }

    private static void testInvalidIdentifiers() {
        if (CentralDomainAdapter.toLegacyIncident(
                new CentralIncidentDto(0L, "No", null, null, null,
                        null, null, null, null)) != null) {
            throw new AssertionError("Invalid incident ID was accepted.");
        }
        if (CentralDomainAdapter.toLegacyAlert(
                new CentralAlertDto(-1L, null, null, null, null,
                        null, null, null, null)) != null) {
            throw new AssertionError("Invalid alert ID was accepted.");
        }
        if (CentralSubjectIdentity.fromNullable(" ") != null) {
            throw new AssertionError("Blank subject was accepted.");
        }
    }

    private static void testErrorMapping() {
        DesktopApiError error = DesktopApiErrorMapper.map(
                new CentralApiException("FORBIDDEN",
                        "Access denied.", 403));
        if (!"FORBIDDEN".equals(error.code())
                || error.retryable()
                || error.httpStatus() != 403) {
            throw new AssertionError("403 desktop error mapping failed.");
        }
        DesktopApiError timeout = DesktopApiErrorMapper.map(
                new CentralApiException("REQUEST_TIMEOUT",
                        "Timed out.", null));
        if (!timeout.retryable()) {
            throw new AssertionError("Timeout was not marked retryable.");
        }
    }

    private static void testLegacyModelCompatibility() throws Exception {
        Alert alert = CentralDomainAdapter.toLegacyAlert(
                CentralAlertDto.from(JsonParser.parseObject(
                        "{\"id\":12,\"sourceIp\":\"192.0.2.1\",\"title\":\"Legacy\",\"severity\":\"MEDIUM\",\"status\":\"ACKNOWLEDGED\",\"detectionId\":null}")));
        Incident incident = CentralDomainAdapter.toLegacyIncident(
                CentralIncidentDto.from(JsonParser.parseObject(
                        "{\"id\":13,\"title\":\"Legacy incident\",\"severity\":\"MEDIUM\",\"status\":\"OPEN\",\"investigatorSubject\":\"subject-only\"}")));
        if (alert == null || incident == null
                || alert.getAssignedTo() != null
                || incident.getInvestigatorId() != null) {
            throw new AssertionError("Legacy compatibility mapping introduced fabricated IDs.");
        }
    }

    private static void testHostTcpConnSummaryExtractionAndFallbacks() throws Exception {
        CentralEventDto hostConn = CentralEventDto.from(JsonParser.parseObject("""
                {"id":50,"sourceKind":"SYSLOG","eventType":"SYSLOG_RFC5424",
                 "sourceAddress":"127.0.0.1","destinationAddress":null,
                 "sourcePort":null,"destinationPort":null,"protocol":"UDP",
                 "provenance":"UNKNOWN","simulationOrigin":false,
                 "protocolContext":{"protocol":"SYSLOG_RFC5424",
                   "exporterAddress":"127.0.0.1","messageId":"HOST_TCP_CONN",
                   "originalMessage":"Host-local passive TCP connection observed: 192.168.18.19:51715 -> 3.161.104.31:443 (ESTABLISHED, pid=3664)",
                   "structuredData":"{\\"elements\\":[{\\"id\\":\\"hostflow@32473\\",\\"params\\":{\\"scope\\":\\"host-local\\",\\"proto\\":\\"TCP\\",\\"localIp\\":\\"192.168.18.19\\",\\"localPort\\":\\"51715\\",\\"remoteIp\\":\\"3.161.104.31\\",\\"remotePort\\":\\"443\\",\\"state\\":\\"ESTABLISHED\\",\\"pid\\":\\"3664\\"}}]}"}}
                """));
        var summary = CentralDomainAdapter.extractHostFlowSummary(hostConn);
        if (summary == null
                || !"192.168.18.19".equals(summary.localIp())
                || !Integer.valueOf(51715).equals(summary.localPort())
                || !"3.161.104.31".equals(summary.remoteIp())
                || !Integer.valueOf(443).equals(summary.remotePort())
                || summary.protocol() != Protocol.TCP) {
            throw new AssertionError("HOST_TCP_CONN summary extraction failed.");
        }
        var mapped = CentralDomainAdapter.toCentralNetworkEvent(hostConn);
        if (mapped == null
                || mapped.provenance() != CentralProvenance.UNKNOWN
                || !"192.168.18.19".equals(mapped.legacyView().getSourceIp())
                || mapped.legacyView().getSourcePort() != 51715
                || !"3.161.104.31".equals(mapped.legacyView().getDestIp())
                || mapped.legacyView().getDestPort() != 443
                || mapped.legacyView().getProtocol() != Protocol.TCP
                || !"127.0.0.1".equals(hostConn.sourceAddress())
                || !"UDP".equals(hostConn.protocol())) {
            throw new AssertionError("HOST_TCP_CONN adaptation or transport preservation failed.");
        }

        // Ordinary Syslog must remain unchanged
        CentralEventDto ordinary = CentralEventDto.from(JsonParser.parseObject("""
                {"id":51,"sourceKind":"SYSLOG","eventType":"SYSLOG_RFC5424",
                 "sourceAddress":"192.0.2.50","protocol":"UDP","provenance":"UNKNOWN",
                 "protocolContext":{"protocol":"SYSLOG_RFC5424","messageId":"AUTH",
                   "structuredData":"{\\"elements\\":[{\\"id\\":\\"hostflow@32473\\",\\"params\\":{\\"localIp\\":\\"1.2.3.4\\"}}]}"}}
                """));
        if (CentralDomainAdapter.extractHostFlowSummary(ordinary) != null
                || !"192.0.2.50".equals(CentralDomainAdapter.toCentralNetworkEvent(ordinary).legacyView().getSourceIp())) {
            throw new AssertionError("Ordinary Syslog event should not use HOST_TCP_CONN override.");
        }

        // Malformed JSON and unsupported SD-ID must fail safely
        CentralEventDto malformed = CentralEventDto.from(JsonParser.parseObject("""
                {"id":52,"sourceKind":"SYSLOG","eventType":"SYSLOG_RFC5424",
                 "sourceAddress":"127.0.0.1","protocol":"UDP","provenance":"UNKNOWN",
                 "protocolContext":{"protocol":"SYSLOG_RFC5424","messageId":"HOST_TCP_CONN",
                   "structuredData":"{broken-json"}}
                """));
        if (CentralDomainAdapter.extractHostFlowSummary(malformed) != null) {
            throw new AssertionError("Malformed structuredData must not produce HostFlowSummary.");
        }

        CentralEventDto unsupported = CentralEventDto.from(JsonParser.parseObject("""
                {"id":53,"sourceKind":"SYSLOG","eventType":"SYSLOG_RFC5424",
                 "sourceAddress":"127.0.0.1","protocol":"UDP","provenance":"UNKNOWN",
                 "protocolContext":{"protocol":"SYSLOG_RFC5424","messageId":"HOST_TCP_CONN",
                   "structuredData":"{\\"elements\\":[{\\"id\\":\\"other@999\\",\\"params\\":{\\"localIp\\":\\"10.0.0.1\\"}}]}"}}
                """));
        if (CentralDomainAdapter.extractHostFlowSummary(unsupported) != null) {
            throw new AssertionError("Unsupported SD-ID must not produce HostFlowSummary.");
        }

        // Partial/invalid fields must remain null rather than fabricated
        CentralEventDto partial = CentralEventDto.from(JsonParser.parseObject("""
                {"id":54,"sourceKind":"SYSLOG","eventType":"SYSLOG_RFC5424",
                 "sourceAddress":"127.0.0.1","protocol":"UDP","provenance":"UNKNOWN",
                 "protocolContext":{"protocol":"SYSLOG_RFC5424","messageId":"HOST_TCP_CONN",
                   "structuredData":"{\\"elements\\":[{\\"id\\":\\"hostflow@32473\\",\\"params\\":{\\"proto\\":\\"TCP\\",\\"localIp\\":\\"192.168.18.19\\",\\"localPort\\":\\"bad\\",\\"remotePort\\":\\"70000\\"}}]}"}}
                """));
        var partialSummary = CentralDomainAdapter.extractHostFlowSummary(partial);
        if (partialSummary == null
                || !"192.168.18.19".equals(partialSummary.localIp())
                || partialSummary.localPort() != null
                || partialSummary.remoteIp() != null
                || partialSummary.remotePort() != null
                || partialSummary.protocol() != Protocol.TCP) {
            throw new AssertionError("Partial/invalid HOST_TCP_CONN fields were fabricated or mishandled.");
        }
    }
}
