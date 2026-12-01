package com.cybnexis.detection;

import com.cybnexis.dsa.CyberLinkedList;
import com.cybnexis.model.Detection;
import com.cybnexis.model.NetworkEvent;
import com.cybnexis.model.enums.IPStatus;
import com.cybnexis.model.enums.Protocol;
import com.cybnexis.model.enums.Severity;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

public final class DetectionLogicTest {

    private static int assertions;

    private DetectionLogicTest() {}

    public static void main(String[] args) {
        testSimulationProvenance();
        testBruteForceWindowAndRearming();
        testPortScanProtocolAndExpiration();
        testDdosGlobalAndPerSourceThresholds();
        testSqlInjectionBoundariesAndPrivacy();
        testAccessPolicyPrivateRanges();
        testSuspiciousIpBoundedHistory();
        System.out.println("Detection logic tests passed (" + assertions + " assertions).");
    }

    private static void testSimulationProvenance() {
        EventGenerator generator = new EventGenerator(EventGenerator.Scenario.MIXED_NORMAL);
        assertTrue(generator.generateNext().isSimulated(),
                "generated demo event is explicitly marked as simulation");
        assertTrue(new NetworkEvent().isSimulated(),
                "unclassified application event defaults to simulation");
    }

    private static void testBruteForceWindowAndRearming() {
        BruteForceDetector detector = new BruteForceDetector(3, 10, 2);
        assertNull(detector.analyse(event(1_000, "198.51.100.1", 22, Protocol.TCP,
                "FAILED_LOGIN", "failed")), "below brute-force threshold");
        assertNull(detector.analyse(event(2_000, "198.51.100.1", 22, Protocol.TCP,
                "FAILED_LOGIN", "failed")), "below brute-force threshold");
        Detection first = detector.analyse(event(3_000, "198.51.100.1", 22, Protocol.TCP,
                "FAILED_LOGIN", "failed"));
        assertEquals(Detection.BRUTE_FORCE, first.getDetectorType(), "brute-force trigger");
        assertNull(detector.analyse(event(4_000, "198.51.100.1", 22, Protocol.TCP,
                "FAILED_LOGIN", "failed")), "no repeated alert per event");
        assertNull(detector.analyse(event(14_000, "198.51.100.1", 22, Protocol.TCP,
                "FAILED_LOGIN", "failed")), "old failures age out");
        assertNull(detector.analyse(event(15_000, "198.51.100.1", 22, Protocol.TCP,
                "FAILED_LOGIN", "failed")), "new window below threshold");
        Detection rearmed = detector.analyse(event(16_000, "198.51.100.1", 22, Protocol.TCP,
                "FAILED_LOGIN", "failed"));
        assertTrue(rearmed != null, "brute-force detector rearms after count drops");

        detector.analyse(event(17_000, "203.0.113.1", 22, Protocol.TCP, "FAILED_LOGIN", "failed"));
        detector.analyse(event(18_000, "203.0.113.2", 22, Protocol.TCP, "FAILED_LOGIN", "failed"));
        detector.analyse(event(19_000, "203.0.113.3", 22, Protocol.TCP, "FAILED_LOGIN", "failed"));
        assertTrue(detector.trackedSourceCount() <= 2, "brute-force state is capped");
        detector.resetAll();
        assertEquals(0, detector.trackedSourceCount(), "brute-force reset clears state");
    }

    private static void testPortScanProtocolAndExpiration() {
        PortScanDetector detector = new PortScanDetector(3, 10, 4);
        assertNull(detector.analyse(event(1_000, "198.51.100.2", 22, Protocol.UDP,
                "PORT_PROBE", "udp")), "non-TCP probe ignored");
        assertNull(detector.analyse(event(2_000, "198.51.100.2", 22, Protocol.TCP,
                "PORT_PROBE", "tcp")), "first port");
        assertNull(detector.analyse(event(3_000, "198.51.100.2", 80, Protocol.TCP,
                "PORT_PROBE", "tcp")), "second port");
        Detection scan = detector.analyse(event(4_000, "198.51.100.2", 443, Protocol.TCP,
                "PORT_PROBE", "tcp"));
        assertTrue(scan != null, "third distinct TCP port triggers scan");
        assertNull(detector.analyse(event(5_000, "198.51.100.2", 443, Protocol.TCP,
                "PORT_PROBE", "tcp")), "same port is not distinct");
        assertNull(detector.analyse(event(15_000, "198.51.100.2", 8080, Protocol.TCP,
                "PORT_PROBE", "tcp")), "expired ports are removed");
        assertNull(detector.analyse(event(16_000, "198.51.100.2", 8081, Protocol.TCP,
                "PORT_PROBE", "tcp")), "two current ports");
        assertTrue(detector.analyse(event(17_000, "198.51.100.2", 8082, Protocol.TCP,
                "PORT_PROBE", "tcp")) != null, "port-scan detector rearms after expiry");

        detector.analyse(event(18_000, "198.51.100.3", 22, Protocol.TCP, "PORT_PROBE", "tcp"));
        detector.analyse(event(19_000, "198.51.100.4", 23, Protocol.TCP, "PORT_PROBE", "tcp"));
        assertTrue(detector.trackedSourceCount() <= 4, "port-scan source state is capped");
    }

    private static void testDdosGlobalAndPerSourceThresholds() {
        DDoSDetector detector = new DDoSDetector(3, 4, 10, 4);
        assertNull(detector.analyse(event(1_000, "198.51.100.1", 80, Protocol.HTTP,
                "HTTP_FLOOD", "GET /")), "global below threshold");
        assertNull(detector.analyse(event(2_000, "198.51.100.2", 80, Protocol.HTTP,
                "HTTP_FLOOD", "GET /")), "global below threshold");
        assertNull(detector.analyse(event(3_000, "198.51.100.3", 80, Protocol.HTTP,
                "HTTP_FLOOD", "GET /")), "global below threshold");
        Detection global = detector.analyse(event(4_000, "198.51.100.1", 80, Protocol.HTTP,
                "HTTP_FLOOD", "GET /"));
        assertTrue(global != null && global.getMatchedSignature().startsWith("GLOBAL_RATE="),
                "global threshold detects distributed volume");
        assertNull(detector.analyse(event(5_000, "198.51.100.2", 80, Protocol.HTTP,
                "HTTP_FLOOD", "GET /")), "global threshold avoids per-event duplicates");
        Detection single = detector.analyse(event(6_000, "198.51.100.1", 80, Protocol.HTTP,
                "HTTP_FLOOD", "GET /"));
        assertTrue(single != null && single.getMatchedSignature().startsWith("SOURCE_RATE="),
                "per-source threshold detects repeated source");
        detector.resetAll();
        assertEquals(0, detector.trackedSourceCount(), "DDoS reset clears source state");
    }

    private static void testSqlInjectionBoundariesAndPrivacy() {
        SQLInjectionDetector detector = new SQLInjectionDetector();
        Detection attack = detector.analyse(event(1_000, "198.51.100.5", 80, Protocol.HTTP,
                "HTTP_REQUEST", "GET /?id=1 UNION SELECT secret FROM users--"));
        assertTrue(attack != null, "SQL signature recognized");
        assertTrue(!attack.getDescription().contains("secret FROM users"),
                "request payload is not copied into detection description");
        assertNull(detector.analyse(event(2_000, "198.51.100.5", 80, Protocol.HTTP,
                "HTTP_REQUEST", "GET /?selection=unionized")), "keyword substrings do not match");
        assertNull(detector.analyse(event(3_000, "198.51.100.5", 22, Protocol.TCP,
                "HTTP_REQUEST", "select")), "non-HTTP event ignored");
    }

    private static void testAccessPolicyPrivateRanges() {
        AccessPolicyDetector detector = new AccessPolicyDetector();
        assertNull(detector.analyse(event(1_000, "172.17.10.1", 3306, Protocol.TCP,
                "CONNECTION", "")), "172.17 is within RFC1918");
        assertNull(detector.analyse(event(2_000, "172.31.10.1", 3306, Protocol.TCP,
                "CONNECTION", "")), "172.31 is within RFC1918");
        assertTrue(detector.analyse(event(3_000, "172.32.10.1", 3306, Protocol.TCP,
                "CONNECTION", "")) != null, "172.32 is outside RFC1918");
        assertTrue(detector.analyse(event(4_000, "8.8.8.8", 3306, Protocol.TCP,
                "CONNECTION", "")) != null, "public source on restricted port");
    }

    private static void testSuspiciousIpBoundedHistory() {
        SuspiciousIPDetector detector = new SuspiciousIPDetector(2);
        detector.updateReputation("198.51.100.9", IPStatus.FLAGGED);
        Detection flagged = detector.analyse(event(1_000, "198.51.100.9", 80, Protocol.TCP,
                "CONNECTION", ""));
        assertEquals(Severity.HIGH, flagged.getSeverity(), "flagged IP severity");
        CyberLinkedList<String> copy = detector.getHistory("198.51.100.9");
        copy.clear();
        assertEquals(1, detector.getHistory("198.51.100.9").size(), "history is returned as a copy");
        detector.analyse(event(2_000, "198.51.100.10", 80, Protocol.TCP, "CONNECTION", ""));
        detector.analyse(event(3_000, "198.51.100.11", 80, Protocol.TCP, "CONNECTION", ""));
        assertTrue(detector.trackedSourceCount() <= 2, "suspicious-IP histories are capped");
    }

    private static NetworkEvent event(long epochMillis, String sourceIp, int destinationPort,
                                      Protocol protocol, String eventType, String detail) {
        NetworkEvent event = new NetworkEvent(sourceIp, "10.0.0.1", 50_000, destinationPort,
                protocol, eventType, detail, "TEST_FIXTURE");
        event.setTimestamp(LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis),
                ZoneId.systemDefault()));
        return event;
    }

    private static void assertNull(Object actual, String message) {
        assertions++;
        if (actual != null) throw new AssertionError(message + ": expected null, got " + actual);
    }

    private static void assertTrue(boolean value, String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }

    private static void assertEquals(Object expected, Object actual, String message) {
        assertions++;
        if (expected == null ? actual != null : !expected.equals(actual)) {
            throw new AssertionError(message + ": expected <" + expected + "> but was <" + actual + ">");
        }
    }
}
