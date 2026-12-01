package com.cybnexis.ui.panels;

import com.cybnexis.config.AppSession;
import com.cybnexis.forensics.IntegrityVerifier;
import com.cybnexis.forensics.TimelineBuilder;
import com.cybnexis.model.Evidence;
import com.cybnexis.service.EvidenceService;
import com.cybnexis.service.IncidentService;
import com.cybnexis.ui.components.CyberTable;
import com.cybnexis.ui.util.UITheme;
import com.cybnexis.ui.util.UIIcons;
import com.cybnexis.util.DateUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

public class ForensicsPanel extends JPanel {

    private record EvidenceVerification(Evidence evidence,
                                        IntegrityVerifier.VerificationResult result) {}

    private final EvidenceService  evidenceService;
    private final IncidentService  incidentService;
    private final IntegrityVerifier verifier = new IntegrityVerifier();
    private final TimelineBuilder  timeline = new TimelineBuilder();

    private final String[] COLS = {"ID","Incident","Title","SHA-256 Hash","Collected At","Collected By","File Path"};
    private final DefaultTableModel model = new DefaultTableModel(COLS, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    private final CyberTable table;
    private JTextField incidentIdField;
    private JTextArea  timelineArea;

    public ForensicsPanel(EvidenceService evidenceService, IncidentService incidentService) {
        this.evidenceService = evidenceService;
        this.incidentService = incidentService;

        setBackground(UITheme.BG_PRIMARY);
        setLayout(new BorderLayout(0, UITheme.PAD_MD));
        setBorder(new EmptyBorder(UITheme.PAD_LG, UITheme.PAD_LG, UITheme.PAD_LG, UITheme.PAD_LG));

        table = new CyberTable(model);
        table.getColumnModel().getColumn(0).setPreferredWidth(50);
        table.getColumnModel().getColumn(3).setPreferredWidth(200);
        table.getColumnModel().getColumn(6).setPreferredWidth(250);

        add(buildHeader(),        BorderLayout.NORTH);
        add(buildCenter(),        BorderLayout.CENTER);
        add(buildActionBar(),     BorderLayout.SOUTH);
    }

    private JPanel buildHeader() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(UITheme.BG_PRIMARY);
        p.setBorder(new EmptyBorder(0,0,UITheme.PAD_SM,0));

        JLabel title = UITheme.iconLabel("Digital Forensics & Evidence", UITheme.FONT_TITLE, UITheme.TEXT_PRIMARY, UIIcons.Name.FILE);
        JLabel sub   = UITheme.label("SHA-256 integrity verification · Timeline reconstruction (MergeSort) · Investigation steps (Stack) — integrity only, not legal admissibility",
                                     UITheme.FONT_SMALL, UITheme.TEXT_MUTED);
        JPanel left = new JPanel(new GridLayout(2,1)); left.setBackground(UITheme.BG_PRIMARY);
        left.add(title); left.add(sub);

        // Incident filter
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        right.setBackground(UITheme.BG_PRIMARY);
        right.add(UITheme.label("Incident ID:", UITheme.FONT_BODY, UITheme.TEXT_SECONDARY));
        incidentIdField = new JTextField("", 8);
        incidentIdField.setBackground(UITheme.BG_CARD);
        incidentIdField.setForeground(UITheme.TEXT_PRIMARY);
        JButton loadBtn = UITheme.ghostButton("Load Evidence");
        loadBtn.addActionListener(e -> loadEvidence());
        right.add(incidentIdField); right.add(loadBtn);

        p.add(left, BorderLayout.WEST);
        p.add(right, BorderLayout.EAST);
        return p;
    }

    private JSplitPane buildCenter() {
        JScrollPane tablePane = table.inScrollPane();

        // Timeline panel
        JPanel timelinePanel = new JPanel(new BorderLayout(0, UITheme.PAD_SM));
        timelinePanel.setBackground(UITheme.BG_CARD);
        timelinePanel.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
            new EmptyBorder(UITheme.PAD_SM, UITheme.PAD_SM, UITheme.PAD_SM, UITheme.PAD_SM)));

        JLabel tlTitle = UITheme.iconLabel("Investigation Timeline (MergeSort by timestamp)", UITheme.FONT_SUBHEADING, UITheme.ACCENT_CYAN, UIIcons.Name.TIMELINE);
        timelineArea = new JTextArea();
        timelineArea.setEditable(false);
        timelineArea.setFont(UITheme.FONT_MONO);
        timelineArea.setBackground(UITheme.BG_PRIMARY);
        timelineArea.setForeground(UITheme.TEXT_SECONDARY);
        timelineArea.setText("Load evidence for an incident to see its timeline.");

        timelinePanel.add(tlTitle, BorderLayout.NORTH);
        timelinePanel.add(new JScrollPane(timelineArea), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tablePane, timelinePanel);
        split.setDividerLocation(300);
        split.setBackground(UITheme.BG_PRIMARY);
        return split;
    }

    private JPanel buildActionBar() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, UITheme.PAD_SM, UITheme.PAD_SM));
        p.setBackground(UITheme.BG_SECONDARY);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(UITheme.BORDER_COLOR),
            new EmptyBorder(UITheme.PAD_SM, UITheme.PAD_MD, UITheme.PAD_SM, UITheme.PAD_MD)));

        JButton collectBtn = UITheme.primaryButton("Collect Text Evidence", UIIcons.Name.ADD);
        JButton verifyBtn  = UITheme.ghostButton("Verify SHA-256", UIIcons.Name.VERIFY);
        JButton stepBtn    = UITheme.ghostButton("Add Investigation Step", UIIcons.Name.EDIT);
        JButton timelineBtn= UITheme.ghostButton("Build Timeline", UIIcons.Name.TIMELINE);

        collectBtn.addActionListener(e -> collectTextEvidence());
        verifyBtn.addActionListener(e  -> verifySelected());
        stepBtn.addActionListener(e    -> addStep());
        timelineBtn.addActionListener(e-> buildTimeline());

        p.add(collectBtn); p.add(verifyBtn); p.add(stepBtn); p.add(timelineBtn);
        return p;
    }

    // ── Data ──────────────────────────────────────────────────
    private void loadEvidence() {
        String idStr = incidentIdField.getText().trim();
        if (idStr.isEmpty()) { JOptionPane.showMessageDialog(this, "Enter an Incident ID."); return; }
        long incId;
        try { incId = Long.parseLong(idStr); }
        catch (NumberFormatException ex) { JOptionPane.showMessageDialog(this, "Invalid incident ID."); return; }

        new SwingWorker<List<Evidence>, Void>() {
            @Override protected List<Evidence> doInBackground() throws Exception {
                return evidenceService.getForIncident(incId);
            }
            @Override protected void done() {
                try {
                    model.setRowCount(0);
                    for (Evidence e : get()) {
                        model.addRow(new Object[]{
                            e.getId(), e.getIncidentId(), e.getTitle(),
                            e.getSha256Hash() != null ? e.getSha256Hash().substring(0, 16) + "…" : "—",
                            DateUtil.format(e.getCollectedAt()),
                            e.getCollectedBy() != null ? e.getCollectedBy() : "—",
                            e.getFilePath() != null ? e.getFilePath() : "—"
                        });
                    }
                } catch (Exception ex) { showServiceError(); }
            }
        }.execute();
    }

    // ── Actions ───────────────────────────────────────────────
    private void collectTextEvidence() {
        String idStr = incidentIdField.getText().trim();
        if (idStr.isEmpty()) { JOptionPane.showMessageDialog(this, "Enter an Incident ID first."); return; }
        long incId;
        try { incId = Long.parseLong(idStr); }
        catch (NumberFormatException ex) { JOptionPane.showMessageDialog(this, "Invalid incident ID."); return; }

        JTextField titleFld = new JTextField(25);
        JTextArea contentArea = new JTextArea(6, 25);
        contentArea.setLineWrap(true);
        JPanel form = new JPanel(new GridLayout(0,1,0,6));
        form.add(new JLabel("Evidence Title:")); form.add(titleFld);
        form.add(new JLabel("Content/Notes:")); form.add(new JScrollPane(contentArea));

        int r = JOptionPane.showConfirmDialog(this, form, "Collect Text Evidence", JOptionPane.OK_CANCEL_OPTION);
        if (r != JOptionPane.OK_OPTION) return;
        String t = titleFld.getText().trim();
        String c = contentArea.getText().trim();
        if (t.isEmpty() || c.isEmpty()) { JOptionPane.showMessageDialog(this, "Title and content are required."); return; }

        long finalIncId = incId;
        var user = AppSession.getInstance().getCurrentUser();
        new SwingWorker<Void, Void>() {
            @Override protected Void doInBackground() throws Exception {
                evidenceService.collectTextEvidence(c, finalIncId, t, "Analyst note", user);
                return null;
            }
            @Override protected void done() {
                try { get(); loadEvidence(); }
                catch (Exception ex) { showServiceError(); }
            }
        }.execute();
    }

    private void verifySelected() {
        int row = table.getSelectedRow();
        if (row < 0) { JOptionPane.showMessageDialog(this, "Select an evidence record first."); return; }
        long id = (long) model.getValueAt(row, 0);

        new SwingWorker<EvidenceVerification, Void>() {
            @Override protected EvidenceVerification doInBackground() throws Exception {
                Evidence evidence = evidenceService.getById(id);
                return evidence == null ? null
                        : new EvidenceVerification(evidence, verifier.verifyDetailed(evidence));
            }
            @Override protected void done() {
                try {
                    EvidenceVerification verification = get();
                    if (verification == null) return;
                    Evidence ev = verification.evidence();
                    IntegrityVerifier.VerificationResult result = verification.result();
                    String msg  = verifier.getResultMessage(result);
                    String hash = ev.getSha256Hash() != null ? ev.getSha256Hash() : "none";
                    JOptionPane.showMessageDialog(ForensicsPanel.this,
                        msg + "\n\nStored hash: " + hash + "\nSHA-256 verifies integrity only — not authenticity or legal admissibility.",
                        "Integrity Verification",
                        result == IntegrityVerifier.VerificationResult.PASS
                            ? JOptionPane.INFORMATION_MESSAGE : JOptionPane.WARNING_MESSAGE);
                } catch (Exception ex) { showServiceError(); }
            }
        }.execute();
    }

    private void addStep() {
        String step = JOptionPane.showInputDialog(this, "Enter investigation step:", "Add Step", JOptionPane.PLAIN_MESSAGE);
        if (step != null && !step.isBlank()) {
            timeline.pushStep(step);
            JOptionPane.showMessageDialog(this, "Step added to investigation stack.", "Step Added", JOptionPane.INFORMATION_MESSAGE);
        }
    }

    private void buildTimeline() {
        String idText = incidentIdField.getText().trim();
        if (idText.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter an Incident ID first.");
            return;
        }
        final long incidentId;
        try {
            incidentId = Long.parseLong(idText);
        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(this, "Invalid incident ID.");
            return;
        }
        new SwingWorker<String, Void>() {
            @Override protected String doInBackground() throws Exception {
                List<Evidence> evidence = evidenceService.getForIncident(incidentId);
                List<TimelineBuilder.TimelineEntry> entries = timeline.build(evidence, List.of());
                StringBuilder output = new StringBuilder();
                for (TimelineBuilder.TimelineEntry entry : entries) {
                    output.append("[").append(entry.timestamp).append("] ")
                            .append(entry.type).append(": ").append(entry.summary).append("\n");
                }
                return output.length() == 0 ? "No timeline entries yet." : output.toString();
            }
            @Override protected void done() {
                try {
                    timelineArea.setText(get());
                } catch (Exception ex) { showServiceError(); }
            }
        }.execute();
    }

    private void showServiceError() {
        JOptionPane.showMessageDialog(this,
                "The evidence operation failed. Check database and file availability.",
                "Operation Failed", JOptionPane.ERROR_MESSAGE);
    }
}
