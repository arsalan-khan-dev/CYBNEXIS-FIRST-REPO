package com.cybnexis.util;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import com.cybnexis.model.Alert;
import com.cybnexis.model.enums.AlertStatus;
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

        File target = File.createTempFile("cybnexis-csv-security-", ".csv");
        try {
            CSVExporter.exportAlerts(new ArrayList<>(java.util.List.of(alert)),
                    target.getAbsolutePath());
            String csv = Files.readString(target.toPath());
            if (!csv.contains("\"'-1+SUM(1,1)\"")) {
                throw new AssertionError("Formula-like negative text was not neutralized.");
            }
        } finally {
            Files.deleteIfExists(target.toPath());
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
        System.out.println("CSV export security tests passed (formula and negative numeric checks).");
    }
}
