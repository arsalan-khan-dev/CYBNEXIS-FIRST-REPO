package com.cybnexis.ui.panels;

import com.cybnexis.integration.mode.BackendMode;
import com.cybnexis.integration.mode.BackendModeConfiguration;
import com.cybnexis.integration.mode.BackendModeRouter;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

public final class DashboardPanelTest {

    private DashboardPanelTest() {}

    public static void main(String[] args) throws Exception {
        testCentralModeDisablesSimulationAndLegacySummaries();
        testLegacyModeLabelsSimulationExplicitly();
        System.out.println("Dashboard panel tests passed (2 cases).");
    }

    private static void testCentralModeDisablesSimulationAndLegacySummaries()
            throws Exception {
        BackendModeRouter router = new BackendModeRouter(
                BackendModeConfiguration.of(BackendMode.CENTRAL),
                null, null, null);
        SwingUtilities.invokeAndWait(() -> {
            DashboardPanel panel = new DashboardPanel(null, null, null, router);
            List<Component> components = descendants(panel);
            long unavailableMetrics = components.stream()
                    .filter(JLabel.class::isInstance)
                    .map(JLabel.class::cast)
                    .filter(label -> "N/A".equals(label.getText()))
                    .count();
            boolean simulationDisabled = components.stream()
                    .filter(JButton.class::isInstance)
                    .map(JButton.class::cast)
                    .anyMatch(button -> !button.isEnabled()
                            && "Simulation Disabled".equals(button.getText()));
            boolean scenarioDisabled = components.stream()
                    .filter(JComboBox.class::isInstance)
                    .map(JComboBox.class::cast)
                    .anyMatch(box -> !box.isEnabled());
            boolean centralStatus = components.stream()
                    .filter(JLabel.class::isInstance)
                    .map(JLabel.class::cast)
                    .anyMatch(label -> "CENTRAL | SIMULATION DISABLED"
                            .equals(label.getText()));
            boolean centralGuidance = components.stream()
                    .filter(JLabel.class::isInstance)
                    .map(JLabel.class::cast)
                    .anyMatch(label -> label.getText() != null
                            && label.getText().contains(
                                    "local simulation is disabled"));
            boolean centralReadbackLabel = components.stream()
                    .filter(JLabel.class::isInstance)
                    .map(JLabel.class::cast)
                    .anyMatch(label -> "Central Event Readback"
                            .equals(label.getText()));
            boolean noLiveFeedClaim = components.stream()
                    .filter(JTextArea.class::isInstance)
                    .map(JTextArea.class::cast)
                    .anyMatch(area -> area.getText().contains(
                            "No live feed is implied"));

            if (unavailableMetrics != 4 || !simulationDisabled
                    || !scenarioDisabled || !centralStatus || !centralGuidance
                    || !centralReadbackLabel || !noLiveFeedClaim) {
                throw new AssertionError(
                        "CENTRAL mode must not expose legacy dashboard data or simulation.");
            }
            panel.stopRefresh();
        });
    }

    private static void testLegacyModeLabelsSimulationExplicitly()
            throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            DashboardPanel panel = new DashboardPanel(null, null, null);
            List<Component> components = descendants(panel);
            boolean simulationStatus = components.stream()
                    .filter(JLabel.class::isInstance)
                    .map(JLabel.class::cast)
                    .anyMatch(label -> "SIMULATION STOPPED".equals(label.getText()));
            boolean simulationButton = components.stream()
                    .filter(JButton.class::isInstance)
                    .map(JButton.class::cast)
                    .anyMatch(button -> button.isEnabled()
                            && "Start Simulation".equals(button.getText()));
            if (!simulationStatus || !simulationButton) {
                throw new AssertionError(
                        "LEGACY mode must identify its local engine as simulation.");
            }
            panel.stopRefresh();
        });
    }

    private static List<Component> descendants(Container root) {
        List<Component> result = new ArrayList<>();
        for (Component component : root.getComponents()) {
            result.add(component);
            if (component instanceof Container container) {
                result.addAll(descendants(container));
            }
        }
        return result;
    }
}
