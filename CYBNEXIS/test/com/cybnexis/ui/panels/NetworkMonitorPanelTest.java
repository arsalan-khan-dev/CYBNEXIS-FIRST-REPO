package com.cybnexis.ui.panels;

import com.cybnexis.integration.dto.CentralEventDto;
import com.cybnexis.integration.json.JsonParser;
import com.cybnexis.integration.mode.BackendMode;
import com.cybnexis.integration.mode.BackendModeConfiguration;
import com.cybnexis.integration.mode.BackendModeRouter;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

public final class NetworkMonitorPanelTest {

    private NetworkMonitorPanelTest() {}

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(NetworkMonitorPanelTest::testSelectedEventDetails);
        System.out.println("Desktop event detail panel tests passed.");
    }

    private static void testSelectedEventDetails() {
        BackendModeRouter unavailableCentral = new BackendModeRouter(
                BackendModeConfiguration.of(BackendMode.CENTRAL),
                null, null, null);
        NetworkMonitorPanel panel =
                new NetworkMonitorPanel(null, null, unavailableCentral);
        List<String> labels = new ArrayList<>();
        collectLabels(panel, labels);
        if (labels.stream().noneMatch(label ->
                label.contains("No live-source availability is implied"))) {
            throw new AssertionError(
                    "Central event history must not be presented as a verified live feed.");
        }

        CentralEventDto ipfix = CentralEventDto.from(JsonParser.parseObject("""
                {"id":31,"eventId":"ipfix-31","sourceKind":"NETWORK_FLOW",
                 "eventType":"IPFIX_FLOW","sourceAddress":"192.0.2.1",
                 "destinationAddress":"198.51.100.1","provenance":"REAL",
                 "protocolContext":{"protocol":"IPFIX",
                   "observationDomainId":42,"exportMetadata":{"sequenceNumber":"9"}}}
                """));
        String longMessage = "syslog-event-" + "x".repeat(9000);
        CentralEventDto syslog = CentralEventDto.from(JsonParser.parseObject(
                "{\"id\":32,\"eventId\":\"syslog-32\",\"sourceKind\":\"SYSLOG\","
                        + "\"eventType\":\"SYSLOG_RFC5424\",\"provenance\":\"UNKNOWN\","
                        + "\"protocolContext\":{\"protocol\":\"SYSLOG_RFC5424\","
                        + "\"originalMessage\":\"" + longMessage + "\","
                        + "\"facility\":\"AUTH\",\"protocolSeverity\":\"WARNING\","
                        + "\"structuredData\":\"[origin host=\\\"edge\\\"]\"}}"));

        panel.addCentralEvent(ipfix);
        panel.addCentralEvent(syslog);
        panel.eventTable().setRowSelectionInterval(1, 1);
        String selectedSyslog = panel.detailsArea().getText();
        if (!selectedSyslog.contains("SYSLOG INVESTIGATION CONTEXT")
                || !selectedSyslog.contains(longMessage)
                || !selectedSyslog.contains("[origin host=\"edge\"]")
                || !selectedSyslog.contains("UNKNOWN (source not verified)")
                || !panel.detailsArea().getLineWrap()) {
            throw new AssertionError("Selected Syslog details were not rendered readably.");
        }

        panel.eventTable().setRowSelectionInterval(0, 0);
        String selectedIpfix = panel.detailsArea().getText();
        if (!selectedIpfix.contains("IPFIX INVESTIGATION CONTEXT")
                || !selectedIpfix.contains("Observation domain ID: 42")
                || !selectedIpfix.contains(
                        "Provenance: REAL (legacy value; source verification not established)")
                || !"REAL (UNVERIFIED)".equals(
                        panel.eventTable().getValueAt(0, 7))) {
            throw new AssertionError("Event selection did not navigate to IPFIX details.");
        }
    }

    private static void collectLabels(Container container, List<String> labels) {
        for (Component component : container.getComponents()) {
            if (component instanceof JLabel label) labels.add(label.getText());
            if (component instanceof Container child) collectLabels(child, labels);
        }
    }
}
