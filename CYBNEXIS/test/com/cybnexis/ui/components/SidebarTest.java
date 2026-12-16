package com.cybnexis.ui.components;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

public final class SidebarTest {

    private SidebarTest() {}

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(SidebarTest::testCentralNavigation);
        System.out.println("Sidebar tests passed (1 case).");
    }

    private static void testCentralNavigation() {
        Sidebar sidebar = new Sidebar(true);
        List<String> labels = new ArrayList<>();
        collectLabels(sidebar, labels);

        for (String supported : List.of(
                Sidebar.NAV_DASHBOARD,
                Sidebar.NAV_NETWORK,
                Sidebar.NAV_ALERTS,
                Sidebar.NAV_INCIDENTS,
                Sidebar.NAV_FORENSICS,
                Sidebar.NAV_GRAPH,
                Sidebar.NAV_AUDIT,
                Sidebar.NAV_REPORTS)) {
            if (!labels.contains(supported)) {
                throw new AssertionError(
                        "Central navigation is missing supported panel: " + supported);
            }
        }
        for (String localOnly : List.of(
                Sidebar.NAV_THREAT,
                Sidebar.NAV_BLOCKLIST,
                Sidebar.NAV_ADMIN)) {
            if (labels.contains(localOnly)) {
                throw new AssertionError(
                        "Central navigation exposed a local-only panel: " + localOnly);
            }
        }
    }

    private static void collectLabels(Container container, List<String> labels) {
        for (Component component : container.getComponents()) {
            if (component instanceof JLabel label) labels.add(label.getText());
            if (component instanceof Container child) collectLabels(child, labels);
        }
    }
}
