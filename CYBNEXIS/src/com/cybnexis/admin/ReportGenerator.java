package com.cybnexis.admin;

import com.cybnexis.config.AppConfig;
import com.cybnexis.model.Alert;
import com.cybnexis.model.Incident;
import com.cybnexis.service.AlertService;
import com.cybnexis.service.IncidentService;
import com.cybnexis.util.CSVExporter;
import com.cybnexis.util.DateUtil;

import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.logging.Logger;

/**
 * Generates CSV and PDF reports.
 * PDF generation uses OpenPDF (lib/openpdf-*.jar).
 * Falls back to plain-text report if OpenPDF is not on classpath.
 */
public class ReportGenerator {

    private static final Logger LOG = Logger.getLogger(ReportGenerator.class.getName());
    private final String reportsDir;
    private final AlertService    alertService;
    private final IncidentService incidentService;

    public ReportGenerator(AlertService alertService, IncidentService incidentService) {
        this.alertService    = alertService;
        this.incidentService = incidentService;
        this.reportsDir      = AppConfig.getInstance().getReportsDir();
        new File(reportsDir).mkdirs();
    }

    private String timestamp() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
    }

    // ── CSV reports ───────────────────────────────────────────
    public String exportAlertsCSV() throws Exception {
        List<Alert> alerts = alertService.getAll();
        String path = reportsDir + File.separator + "alerts_" + timestamp() + ".csv";
        CSVExporter.exportAlerts(alerts, path);
        LOG.info("Alerts CSV exported: " + path);
        return path;
    }

    public String exportIncidentsCSV() throws Exception {
        List<Incident> incidents = incidentService.getAll();
        String path = reportsDir + File.separator + "incidents_" + timestamp() + ".csv";
        CSVExporter.exportIncidents(incidents, path);
        LOG.info("Incidents CSV exported: " + path);
        return path;
    }

    // ── PDF report ────────────────────────────────────────────
    public String exportSummaryPDF() throws Exception {
        String path = reportsDir + File.separator + "cybnexis_report_" + timestamp() + ".pdf";
        try {
            generatePDFWithOpenPDF(path);
        } catch (ClassNotFoundException e) {
            LOG.warning("OpenPDF not found — generating plain-text report instead.");
            path = path.replace(".pdf", ".txt");
            generatePlainTextReport(path);
        }
        LOG.info("Summary report generated: " + path);
        return path;
    }

    private void generatePDFWithOpenPDF(String path) throws Exception {
        // Load OpenPDF classes reflectively so code compiles even without the jar
        Class<?> docClass   = Class.forName("com.lowagie.text.Document");
        Class<?> writerClass= Class.forName("com.lowagie.text.pdf.PdfWriter");
        Class<?> paraClass  = Class.forName("com.lowagie.text.Paragraph");
        Class<?> fontClass  = Class.forName("com.lowagie.text.Font");

        Object doc = docClass.getDeclaredConstructor().newInstance();
        try (FileOutputStream fos = new FileOutputStream(path)) {
            writerClass.getMethod("getInstance", docClass, OutputStream.class).invoke(null, doc, fos);
            docClass.getMethod("open").invoke(doc);

            // Title
            addPara(doc, paraClass, fontClass, "CYBNEXIS Security Report", 18, true);
            addPara(doc, paraClass, fontClass, "Generated: " + DateUtil.format(LocalDateTime.now()), 11, false);
            addPara(doc, paraClass, fontClass, " ", 11, false);

            // Alerts summary
            List<Alert> alerts = alertService.getAll();
            addPara(doc, paraClass, fontClass, "ALERT SUMMARY", 14, true);
            addPara(doc, paraClass, fontClass, "Total alerts: " + alerts.size(), 11, false);
            long crit = alerts.stream().filter(a -> a.getSeverity().name().equals("CRITICAL")).count();
            long high = alerts.stream().filter(a -> a.getSeverity().name().equals("HIGH")).count();
            addPara(doc, paraClass, fontClass, "Critical: " + crit + "  High: " + high, 11, false);
            addPara(doc, paraClass, fontClass, " ", 11, false);

            // Incidents summary
            List<Incident> incidents = incidentService.getAll();
            addPara(doc, paraClass, fontClass, "INCIDENT SUMMARY", 14, true);
            addPara(doc, paraClass, fontClass, "Total incidents: " + incidents.size(), 11, false);
            long open = incidents.stream().filter(i -> i.getStatus().name().equals("OPEN")).count();
            addPara(doc, paraClass, fontClass, "Open: " + open, 11, false);
            addPara(doc, paraClass, fontClass, " ", 11, false);

            addPara(doc, paraClass, fontClass,
                "NOTE: All detections are potential threats based on simulated events and configured rules. " +
                "Results require human review. This is not a confirmed attack report.", 10, false);

            docClass.getMethod("close").invoke(doc);
        }
    }

    private void addPara(Object doc, Class<?> paraClass, Class<?> fontClass,
                         String text, int size, boolean bold) throws Exception {
        int style = bold ? 1 : 0; // Font.BOLD = 1
        Object font = fontClass.getConstructor(int.class, float.class, int.class)
                               .newInstance(0 /*HELVETICA*/, (float) size, style);
        Object para = paraClass.getConstructor(String.class, fontClass).newInstance(text, font);
        doc.getClass().getMethod("add", Class.forName("com.lowagie.text.Element")).invoke(doc, para);
    }

    private void generatePlainTextReport(String path) throws IOException {
        try (PrintWriter pw = new PrintWriter(new FileWriter(path))) {
            pw.println("=== CYBNEXIS SECURITY REPORT ===");
            pw.println("Generated: " + DateUtil.format(LocalDateTime.now()));
            pw.println();
            try {
                List<Alert> alerts = alertService.getAll();
                pw.println("ALERTS: " + alerts.size() + " total");
                for (Alert a : alerts)
                    pw.printf("  [%s] %s — %s%n", a.getSeverity(), a.getTitle(), a.getStatus());
                pw.println();
                List<Incident> incidents = incidentService.getAll();
                pw.println("INCIDENTS: " + incidents.size() + " total");
                for (Incident i : incidents)
                    pw.printf("  [%s] %s — %s%n", i.getSeverity(), i.getTitle(), i.getStatus());
            } catch (Exception e) {
                pw.println("Unable to load current alert and incident data.");
            }
            pw.println();
            pw.println("NOTE: All results are potential threats from simulated events requiring human review.");
        }
    }
}
