package com.cybnexis.admin;

import com.cybnexis.model.Alert;
import com.cybnexis.model.Evidence;
import com.cybnexis.integration.dto.CentralAlertDto;
import com.cybnexis.integration.dto.CentralDetectionDto;
import com.cybnexis.integration.dto.CentralEventDto;
import com.cybnexis.integration.dto.CentralIncidentDto;
import com.cybnexis.service.AlertService;
import com.cybnexis.service.IncidentService;
import com.cybnexis.util.HashUtil;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.OffsetDateTime;
import java.util.List;

public final class ReportGeneratorTest {
    private ReportGeneratorTest() {}

    public static void main(String[] args) throws Exception {
        Path work = Path.of("build", "test-work", "reports");
        Path output = work.resolve("summary.txt");
        Files.createDirectories(work);
        Alert alert = new Alert();
        alert.setTitle("Tést — alert");
        AlertService alerts = new AlertService(null) {
            @Override
            public List<Alert> getAll() {
                return List.of(alert);
            }
        };
        IncidentService incidents = new IncidentService(null) {
            @Override
            public List<com.cybnexis.model.Incident> getAll() {
                return List.of();
            }
        };
        ReportGenerator generator = new ReportGenerator(alerts, incidents, work);

        Method generatePlainText = ReportGenerator.class.getDeclaredMethod(
                "generatePlainTextReport", String.class);
        generatePlainText.setAccessible(true);
        try {
            generatePlainText.invoke(generator, output.toString());
            String report = Files.readString(output, StandardCharsets.UTF_8);
            String generated = report.lines()
                    .filter(line -> line.startsWith("Generated: "))
                    .findFirst().orElseThrow()
                    .substring("Generated: ".length());
            OffsetDateTime.parse(generated);
            check(report.contains("Tést — alert"),
                    "plain-text fallback preserves UTF-8 alert text");
            check(report.contains("does not include per-record source provenance")
                            && report.contains("source provenance may be unknown")
                            && !report.contains("simulated events"),
                    "summary accurately disclaims provenance and simulation status");

            CentralAlertDto centralAlert = new CentralAlertDto(
                    7L, 3L, "192.0.2.1", "=HYPERLINK(\"bad\")",
                    "Description", "HIGH", "NEW",
                    "2026-12-06T09:10:11Z", "2026-12-06T09:12:13Z",
                    12L, "evt-12", "+IMPORTXML(A1)", List.of(5L));
            Path alertCsv = work.resolve("alerts.csv");
            ReportGenerator.exportCentralAlertsCSV(List.of(centralAlert), alertCsv);
            String alertsCsv = Files.readString(alertCsv, StandardCharsets.UTF_8);
            check(alertsCsv.contains("Generated at: ")
                            && alertsCsv.contains("2026-12-06T09:10:11Z")
                            && alertsCsv.contains("HIGH")
                            && alertsCsv.contains("'=HYPERLINK")
                            && alertsCsv.contains("'+IMPORTXML"),
                    "central alert export retains timestamps/severity and neutralizes formulas");

            CentralIncidentDto centralIncident = new CentralIncidentDto(
                    5L, "=incident", "details", "CRITICAL", "OPEN", "analyst",
                    "-cmd", "2026-12-05T00:00:00Z", "2026-12-06T00:00:00Z",
                    List.of(7L));
            Path incidentCsv = work.resolve("incidents.csv");
            ReportGenerator.exportCentralIncidentsCSV(
                    List.of(centralIncident), incidentCsv);
            String incidentsCsv = Files.readString(incidentCsv, StandardCharsets.UTF_8);
            check(incidentsCsv.contains("CRITICAL") && incidentsCsv.contains("analyst")
                            && incidentsCsv.contains("'=incident")
                            && incidentsCsv.contains("'-cmd"),
                    "incident report includes severity/provenance and protects formula fields");

            Path evidenceFile = work.resolve("evidence.txt");
            Files.writeString(evidenceFile, "test evidence payload", StandardCharsets.UTF_8);
            Evidence evidence = new Evidence();
            evidence.setId(9);
            evidence.setIncidentId(5);
            evidence.setTitle("=evidence");
            evidence.setFilePath(evidenceFile.toString());
            evidence.setCollectedAt(java.time.LocalDateTime.parse("2026-12-06T10:11:12"));
            evidence.setCollectedBy(14);
            evidence.setSourceEventId(12L);
            evidence.setSha256Hash(HashUtil.sha256File(evidenceFile.toFile()));
            Path evidenceCsv = work.resolve("evidence.csv");
            ReportGenerator.exportEvidenceCSV(List.of(evidence), evidenceCsv);
            String evidenceReport = Files.readString(evidenceCsv, StandardCharsets.UTF_8);
            check(evidenceReport.contains(evidence.getSha256Hash())
                            && evidenceReport.contains("PASS")
                            && evidenceReport.contains("2026-12-06T10:11:12")
                            && evidenceReport.contains("'=evidence"),
                    "evidence report records collection time and verifies content SHA-256");

            CentralEventDto forensicEvent = new CentralEventDto(
                    12L, "deploy", "evt-12", "collector", "LOGIN",
                    "192.0.2.1", "198.51.100.4", 1234, 443, "TCP",
                    2L, 200L, "2026-12-06T09:10:11Z", "2026-12-06T09:10:12Z",
                    "2026-12-06T09:10:13Z", "DETECTED", false, "corr-1",
                    "sensor-1", "collector-1", "192.0.2.1", 1L, 4L,
                    "2026-12-06T09:10:14Z", "{}", null,
                    List.of(new CentralDetectionDto("RULE-1", "HIGH", 80.0,
                            null, "Potential event", "2026-12-06T09:10:11Z")), true);
            Path forensicCsv = work.resolve("forensic-events.csv");
            ReportGenerator.exportForensicEventsCSV(List.of(forensicEvent), forensicCsv);
            String forensicReport = Files.readString(forensicCsv, StandardCharsets.UTF_8);
            String metadataHash = forensicReport.lines().skip(2).findFirst().orElse("");
            check(forensicReport.contains("Provenance") && forensicReport.contains("sensor-1")
                            && forensicReport.contains("2026-12-06T09:10:11Z")
                            && forensicReport.contains("HIGH")
                            && metadataHash.matches(".*,[0-9a-f]{64}$"),
                    "forensic event report includes provenance and SHA-256 metadata digest");

            Path pdfTarget = work.resolve("summary.pdf");
            String savedPdf = ReportGenerator.exportCentralPdf(
                    "Test report", ReportGenerator.forensicEventLines(List.of(forensicEvent)),
                    pdfTarget);
            byte[] pdfBytes = Files.readAllBytes(Path.of(savedPdf));
            check(pdfBytes.length > 0
                            && (new String(pdfBytes, StandardCharsets.ISO_8859_1)
                            .startsWith("%PDF")
                            || savedPdf.endsWith(".txt")),
                    "PDF report is generated or safely falls back to timestamped text");

            Path incidentPdf = work.resolve("incident-report.pdf");
            String savedIncidentPdf = ReportGenerator.exportCentralPdf(
                    "Incident report",
                    ReportGenerator.centralIncidentLines(List.of(centralIncident)),
                    incidentPdf);
            check(Files.size(Path.of(savedIncidentPdf)) > 0,
                    "filtered incident report produces a non-empty PDF/text artifact");
        } finally {
            try (var files = Files.walk(work)) {
                files.sorted(java.util.Comparator.reverseOrder())
                        .forEach(path -> {
                            try { Files.deleteIfExists(path); }
                            catch (Exception ex) { throw new RuntimeException(ex); }
                        });
            }
        }
        System.out.println("Report generator tests passed (8 assertions).");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
