package com.cybnexis.ui.panels;

import com.cybnexis.integration.mode.BackendMode;
import com.cybnexis.integration.mode.BackendModeConfiguration;
import com.cybnexis.integration.mode.BackendModeRouter;

import javax.swing.JButton;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

public final class CentralPanelRegistrationTest {

    private CentralPanelRegistrationTest() {}

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(CentralPanelRegistrationTest::testCentralPanels);
        System.out.println("Central panel registration tests passed (1 case).");
    }

    private static void testCentralPanels() {
        BackendModeRouter router = new BackendModeRouter(
                BackendModeConfiguration.of(BackendMode.CENTRAL),
                null, null, null);

        AdminPanel auditPanel = new AdminPanel(null, null, null, router);
        JTabbedPane tabs = descendants(auditPanel).stream()
                .filter(JTabbedPane.class::isInstance)
                .map(JTabbedPane.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError("Central audit tab is missing."));
        if (tabs.getTabCount() != 1 || !"Audit Log".equals(tabs.getTitleAt(0))) {
            throw new AssertionError("Central mode must not expose local user-management operations.");
        }

        ForensicsPanel forensics = new ForensicsPanel(null, router);
        assertButtons(forensics, List.of(
                "Load Central Events", "Export Selected Event", "Verify Exported Evidence"));
        assertNotButtons(forensics, List.of("Collect Text Evidence", "Add Investigation Step"));

        GraphAnalysisPanel graph = new GraphAnalysisPanel(null, router);
        assertButtons(graph, List.of("Build Graph", "Run BFS", "Run DFS"));

        ReportsPanel reports = new ReportsPanel(null, null, router);
        assertButtons(reports, List.of(
                "Export Central Alerts CSV",
                "Export Central Incidents CSV",
                "Export Forensic Events CSV",
                "Export Alerts PDF",
                "Export Incidents PDF",
                "Export Forensic Events PDF",
                "Export Summary PDF"));
    }

    private static void assertButtons(Container root, List<String> expected) {
        List<String> labels = buttonLabels(root);
        for (String label : expected) {
            if (!labels.contains(label)) {
                throw new AssertionError("Central panel action is missing: " + label);
            }
        }
    }

    private static void assertNotButtons(Container root, List<String> unexpected) {
        List<String> labels = buttonLabels(root);
        for (String label : unexpected) {
            if (labels.contains(label)) {
                throw new AssertionError("Central panel exposed a local-only action: " + label);
            }
        }
    }

    private static List<String> buttonLabels(Container root) {
        List<String> labels = new ArrayList<>();
        for (Component component : root.getComponents()) {
            if (component instanceof JButton button) labels.add(button.getText());
            if (component instanceof Container child) labels.addAll(buttonLabels(child));
        }
        return labels;
    }

    private static List<Component> descendants(Container root) {
        List<Component> components = new ArrayList<>();
        for (Component component : root.getComponents()) {
            components.add(component);
            if (component instanceof Container child) components.addAll(descendants(child));
        }
        return components;
    }
}
