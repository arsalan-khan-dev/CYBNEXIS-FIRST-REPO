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
        SwingUtilities.invokeAndWait(
                NetworkMonitorPanelTest::testHostTcpConnTableSummaryAndOrdinarySyslogPreservation);
        SwingUtilities.invokeAndWait(NetworkMonitorPanelTest::testCentralDataClearsAndRefreshes);
        System.out.println("Desktop event detail panel tests passed.");
    }

    private static void testCentralDataClearsAndRefreshes() {
        BackendModeRouter unavailableCentral = new BackendModeRouter(
                BackendModeConfiguration.of(BackendMode.CENTRAL),
                null, null, null);
        NetworkMonitorPanel panel =
                new NetworkMonitorPanel(null, null, unavailableCentral);
        javax.swing.JButton refresh = findButton(panel, "Refresh");
        if (refresh == null || refresh.isEnabled()) {
            throw new AssertionError(
                    "Central event refresh must be visible but unavailable before sign-in.");
        }
        CentralEventDto event = CentralEventDto.from(JsonParser.parseObject("""
                {"id":51,"eventId":"central-51","eventType":"IPFIX_FLOW",
                 "provenance":"UNKNOWN","sourceAddress":"192.0.2.10"}
                """));
        panel.addCentralEvent(event);
        panel.eventTable().setRowSelectionInterval(0, 0);
        if (panel.eventTable().getRowCount() != 1
                || !panel.detailsArea().getText().contains("central-51")) {
            throw new AssertionError("Central event was not available for inspection.");
        }

        panel.clearCentralData();
        if (panel.eventTable().getRowCount() != 0
                || !panel.detailsArea().getText().contains("Sign in to Central")
                || panel.eventTable().getSelectionModel().getMinSelectionIndex() >= 0) {
            throw new AssertionError("Central event data remained visible after sign-out.");
        }
    }

    private static javax.swing.JButton findButton(
            Container container, String text) {
        for (Component component : container.getComponents()) {
            if (component instanceof javax.swing.JButton button
                    && text.equals(button.getText())) {
                return button;
            }
            if (component instanceof Container child) {
                javax.swing.JButton button = findButton(child, text);
                if (button != null) return button;
            }
        }
        return null;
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

    private static void testHostTcpConnTableSummaryAndOrdinarySyslogPreservation() {
        BackendModeRouter unavailableCentral = new BackendModeRouter(
                BackendModeConfiguration.of(BackendMode.CENTRAL),
                null, null, null);
        NetworkMonitorPanel panel =
                new NetworkMonitorPanel(null, null, unavailableCentral);

        CentralEventDto ordinary = CentralEventDto.from(JsonParser.parseObject("""
                {"id":40,"eventId":"syslog-40","sourceKind":"SYSLOG",
                 "eventType":"SYSLOG_RFC5424","sourceAddress":"10.1.2.3",
                 "protocol":"UDP","provenance":"UNKNOWN","correlationId":"corr-plain",
                 "protocolContext":{"protocol":"SYSLOG_RFC5424","messageId":"AUTH",
                   "originalMessage":"plain syslog line",
                   "structuredData":"[origin host=\\"edge\\"]"}}
                """));
        CentralEventDto hostTcpConn = CentralEventDto.from(JsonParser.parseObject("""
                {"id":41,"eventId":"syslog-41","sourceKind":"SYSLOG",
                 "eventType":"SYSLOG_RFC5424","sourceAddress":"127.0.0.1",
                 "protocol":"UDP","provenance":"UNKNOWN","correlationId":"corr-host",
                 "protocolContext":{"protocol":"SYSLOG_RFC5424",
                   "exporterAddress":"127.0.0.1","messageId":"HOST_TCP_CONN",
                   "originalMessage":"Host-local passive TCP connection observed: 192.168.18.19:51715 -> 3.161.104.31:443 (ESTABLISHED, pid=3664)",
                   "structuredData":"{\\"elements\\":[{\\"id\\":\\"hostflow@32473\\",\\"params\\":{\\"scope\\":\\"host-local\\",\\"proto\\":\\"TCP\\",\\"localIp\\":\\"192.168.18.19\\",\\"localPort\\":\\"51715\\",\\"remoteIp\\":\\"3.161.104.31\\",\\"remotePort\\":\\"443\\",\\"state\\":\\"ESTABLISHED\\",\\"pid\\":\\"3664\\"}}]}"}}
                """));
        CentralEventDto partialMalformed = CentralEventDto.from(JsonParser.parseObject("""
                {"id":42,"eventId":"syslog-42","sourceKind":"SYSLOG",
                 "eventType":"SYSLOG_RFC5424","sourceAddress":"127.0.0.1",
                 "protocol":"UDP","provenance":"UNKNOWN","correlationId":"corr-partial",
                 "protocolContext":{"protocol":"SYSLOG_RFC5424",
                   "exporterAddress":"127.0.0.1","messageId":"HOST_TCP_CONN",
                   "structuredData":"{\\"elements\\":[{\\"id\\":\\"hostflow@32473\\",\\"params\\":{\\"proto\\":\\"TCP\\",\\"localIp\\":\\"192.168.18.19\\",\\"localPort\\":\\"notaport\\",\\"remotePort\\":\\"0\\"}}]}"}}
                """));

        panel.addCentralEvent(ordinary);
        panel.addCentralEvent(hostTcpConn);
        panel.addCentralEvent(partialMalformed);

        // Ordinary Syslog row preserved
        if (!"10.1.2.3".equals(panel.eventTable().getValueAt(0, 1))
                || !Integer.valueOf(0).equals(panel.eventTable().getValueAt(0, 2))
                || panel.eventTable().getValueAt(0, 3) != null
                || !Integer.valueOf(0).equals(panel.eventTable().getValueAt(0, 4))
                || !"UDP".equals(String.valueOf(panel.eventTable().getValueAt(0, 5)))
                || !"SYSLOG_RFC5424".equals(panel.eventTable().getValueAt(0, 6))
                || !"UNKNOWN".equals(panel.eventTable().getValueAt(0, 7))
                || !"corr-plain".equals(panel.eventTable().getValueAt(0, 8))) {
            throw new AssertionError("Ordinary Syslog table summary behavior changed.");
        }

        // HOST_TCP_CONN row shows parsed host-flow metadata
        if (!"192.168.18.19".equals(panel.eventTable().getValueAt(1, 1))
                || !Integer.valueOf(51715).equals(panel.eventTable().getValueAt(1, 2))
                || !"3.161.104.31".equals(panel.eventTable().getValueAt(1, 3))
                || !Integer.valueOf(443).equals(panel.eventTable().getValueAt(1, 4))
                || !"TCP".equals(String.valueOf(panel.eventTable().getValueAt(1, 5)))
                || !"SYSLOG_RFC5424".equals(panel.eventTable().getValueAt(1, 6))
                || !"UNKNOWN".equals(panel.eventTable().getValueAt(1, 7))
                || !String.valueOf(panel.eventTable().getValueAt(1, 8))
                        .startsWith("HOST_TCP_CONN:")) {
            throw new AssertionError("HOST_TCP_CONN table summary did not show host-flow fields.");
        }

        // Detail pane preserves original transport envelope untouched
        panel.eventTable().setRowSelectionInterval(1, 1);
        String details = panel.detailsArea().getText();
        if (!details.contains("Source: 127.0.0.1:[Not available]")
                || !details.contains("Transport: UDP")
                || !details.contains("Exporter address: 127.0.0.1")
                || !details.contains("Message ID: HOST_TCP_CONN")) {
            throw new AssertionError("Original Syslog transport envelope was not preserved in details.");
        }

        // Partial/malformed fields remain null rather than fabricated
        if (!"192.168.18.19".equals(panel.eventTable().getValueAt(2, 1))
                || panel.eventTable().getValueAt(2, 2) != null
                || panel.eventTable().getValueAt(2, 3) != null
                || panel.eventTable().getValueAt(2, 4) != null
                || !"TCP".equals(String.valueOf(panel.eventTable().getValueAt(2, 5)))
                || !"UNKNOWN".equals(panel.eventTable().getValueAt(2, 7))) {
            throw new AssertionError("Missing or malformed HOST_TCP_CONN fields must stay null.");
        }
    }

    private static void collectLabels(Container container, List<String> labels) {
        for (Component component : container.getComponents()) {
            if (component instanceof JLabel label) labels.add(label.getText());
            if (component instanceof Container child) collectLabels(child, labels);
        }
    }
}
