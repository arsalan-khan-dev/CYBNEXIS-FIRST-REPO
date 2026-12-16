package com.cybnexis.util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import com.cybnexis.model.Alert;
import com.cybnexis.model.AuditLog;
import com.cybnexis.model.Incident;
import com.cybnexis.model.enums.AlertStatus;
import com.cybnexis.model.enums.IncidentStatus;
import com.cybnexis.model.enums.Severity;

public final class CSVExportSecurityTest {
    private CSVExportSecurityTest() {}

    public static void main(String[] args) throws Exception {
        Alert alert = new Alert();
        alert.setId(1);
        alert.setSourceIp("192.0.2.10");
        alert.setTitle("-1+SUM(1,1)");
        alert.setSeverity(Severity.HIGH);
        alert.setStatus(AlertStatus.NEW);
        alert.setCreatedAt(java.time.LocalDateTime.now());

        java.nio.file.Path target = java.nio.file.Path.of(
                "build", "test-work", "csv-export-security.csv");
        Files.createDirectories(target.getParent());
        try {
            CSVExporter.exportAlerts(new ArrayList<>(java.util.List.of(alert)),
                    target.toString());
            String csv = Files.readString(target);
            if (!csv.contains("\"'-1+SUM(1,1)\"")) {
                throw new AssertionError("Formula-like negative text was not neutralized.");
            }
        } finally {
            Files.deleteIfExists(target);
        }

        Path incidentTarget = target.resolveSibling("csv-incident-security.csv");
        Incident incident = new Incident();
        incident.setTitle("=1+1");
        incident.setStatus(IncidentStatus.OPEN);
        incident.setSeverity(Severity.MEDIUM);
        incident.setResolutionNotes("@SUM(A1:A2)");
        try {
            CSVExporter.exportIncidents(
                    java.util.List.of(incident), incidentTarget.toString());
            String csv = Files.readString(incidentTarget);
            if (!csv.contains("'=1+1") || !csv.contains("'@SUM(A1:A2)")) {
                throw new AssertionError("Incident formulas were not neutralized.");
            }
        } finally {
            Files.deleteIfExists(incidentTarget);
        }

        Path auditTarget = target.resolveSibling("csv-audit-security.csv");
        AuditLog audit = new AuditLog();
        audit.setUsername("\t+SUM(1,1)");
        audit.setDetail("＝SUM(A1:A2)");
        try {
            CSVExporter.exportAuditLog(
                    java.util.List.of(audit), auditTarget.toString());
            String csv = Files.readString(auditTarget);
            if (!csv.contains("'\t+SUM(1,1)") || !csv.contains("'＝SUM(A1:A2)")) {
                throw new AssertionError("Audit-log formulas were not neutralized.");
            }
        } finally {
            Files.deleteIfExists(auditTarget);
        }

        Alert negative = new Alert();
        negative.setTitle("-123.45");
        negative.setSourceIp("198.51.100.10");
        negative.setSeverity(Severity.LOW);
        negative.setStatus(AlertStatus.NEW);
        negative.setCreatedAt(java.time.LocalDateTime.now());
        java.lang.reflect.Method neutralizer =
                CSVExporter.class.getDeclaredMethod("neutralizeSpreadsheetFormula", String.class);
        neutralizer.setAccessible(true);
        String safeNegative = (String) neutralizer.invoke(null, "-123.45");
        if (!"-123.45".equals(safeNegative)) {
            throw new AssertionError("Legitimate negative numeric text was changed.");
        }
        for (String formula : new String[]{
                "=SUM(A1:A2)", "+1+1", "@SUM(A1:A2)",
                "　＝SUM(A1:A2)", "\t+1+1", "\r=SUM(A1:A2)",
                "\n@SUM(A1:A2)", "\uFEFF=SUM(A1:A2)"
        }) {
            String neutralized = (String) neutralizer.invoke(null, formula);
            if (!neutralized.startsWith("'")) {
                throw new AssertionError(
                        "Formula-like text was not neutralized: " + formula);
            }
        }
        if (!"-123.45".equals(
                (String) neutralizer.invoke(null, "-123.45"))
                || !"-1.25e-3".equals(
                (String) neutralizer.invoke(null, "-1.25e-3"))) {
            throw new AssertionError("Legitimate negative numeric text was changed.");
        }
        Files.deleteIfExists(target.getParent());
        System.out.println("CSV export security tests passed (formula and negative numeric checks).");
    }
}
