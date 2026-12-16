package com.cybnexis.collector.host;

import com.cybnexis.collector.syslog.SyslogParser;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HostLocalTelemetryObserverTest {

    @Test
    void parsesActiveNonLoopbackIpv4AndIpv6ConnectionsAndExcludesLoopback() {
        List<String> netstatOutput = List.of(
                "Active Connections",
                "  Proto  Local Address          Foreign Address        State           PID",
                "  TCP    0.0.0.0:135            0.0.0.0:0              LISTENING       492",
                "  TCP    127.0.0.1:3306         127.0.0.1:50120        ESTABLISHED     1212",
                "  TCP    [::1]:8443             [::1]:50121            ESTABLISHED     11044",
                "  TCP    192.168.18.19:50900    142.250.185.46:443     ESTABLISHED     8840",
                "  TCP    [2407:d000:2b:e7d3:996b:ac40:d53f:1c21%14]:50901 [2606:4700:4700::1111]:443 ESTABLISHED 8840"
        );

        var parsed = HostLocalTelemetryObserver.parseNetstatLines(netstatOutput);
        assertEquals(2, parsed.size());

        assertEquals("192.168.18.19", parsed.get(0).localIp());
        assertEquals(50900, parsed.get(0).localPort());
        assertEquals("142.250.185.46", parsed.get(0).remoteIp());
        assertEquals(443, parsed.get(0).remotePort());
        assertEquals("8840", parsed.get(0).pid());

        assertEquals("2407:d000:2b:e7d3:996b:ac40:d53f:1c21", parsed.get(1).localIp());
        assertEquals(50901, parsed.get(1).localPort());
        assertEquals("2606:4700:4700::1111", parsed.get(1).remoteIp());
        assertEquals(443, parsed.get(1).remotePort());
    }

    @Test
    void formatsValidRfc5424DatagramAcceptedBySyslogParser() {
        var conn = new HostLocalTelemetryObserver.ObservedConnection(
                "TCP", "192.168.18.19", 51234, "198.51.100.10", 443, "ESTABLISHED", "4321");
        String datagram = HostLocalTelemetryObserver.formatRfc5424(
                conn, "DESKTOP-HOME", Instant.parse("2026-12-02T05:50:00.123Z"));

        SyslogParser parser = new SyslogParser(8192);
        SyslogParser.ParsedMessage msg = parser.parse(datagram.getBytes(StandardCharsets.UTF_8));

        assertEquals(14, msg.priority());
        assertEquals("DESKTOP-HOME", msg.hostname());
        assertEquals("cybnexis-host-observer", msg.appName());
        assertEquals("4321", msg.procId());
        assertEquals("HOST_TCP_CONN", msg.msgId());
        assertEquals(1, msg.structuredData().size());
        assertEquals("hostflow@32473", msg.structuredData().get(0).id());
        assertEquals("host-local", msg.structuredData().get(0).parameters().get("scope"));
        assertEquals("192.168.18.19", msg.structuredData().get(0).parameters().get("localIp"));
        assertEquals("198.51.100.10", msg.structuredData().get(0).parameters().get("remoteIp"));
        assertTrue(msg.message().contains("192.168.18.19:51234 -> 198.51.100.10:443"));
    }

    @Test
    void rejectsNonLoopbackDeliveryTarget() {
        assertThrows(IllegalArgumentException.class, () ->
                new HostLocalTelemetryObserver("192.168.18.1", 5514, 5, 1, 64));
    }
}
