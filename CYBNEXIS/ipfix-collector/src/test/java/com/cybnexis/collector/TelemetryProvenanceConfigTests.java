package com.cybnexis.collector;

import com.cybnexis.collector.ipfix.ExporterRegistry;
import com.cybnexis.collector.ipfix.IpfixCollectorConfig;
import com.cybnexis.collector.netflowv9.NetflowV9Config;
import com.cybnexis.collector.syslog.SyslogConfig;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TelemetryProvenanceConfigTests {
    private static final List<ExporterRegistry.ExporterRegistration> EXPORTERS =
            List.of(new ExporterRegistry.ExporterRegistration(
                    "192.0.2.10/32", true));

    @Test
    void provenanceDefaultsUnknownAndRejectsUnsupportedValues() {
        assertEquals(TelemetryProvenance.UNKNOWN,
                TelemetryProvenance.parse(null));
        assertEquals(TelemetryProvenance.SIMULATION,
                TelemetryProvenance.parse(" simulation "));
        assertThrows(IllegalArgumentException.class,
                () -> TelemetryProvenance.parse("VIRTUAL"));
    }

    @Test
    void everyUdpProtocolRejectsRealEvenWithAnExporterAllowlist() {
        assertThrows(IllegalArgumentException.class,
                () -> ipfix(TelemetryProvenance.REAL, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> netflow(TelemetryProvenance.REAL, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> syslog(TelemetryProvenance.REAL, List.of()));

        assertThrows(IllegalArgumentException.class,
                () -> ipfix(TelemetryProvenance.REAL, EXPORTERS));
        assertThrows(IllegalArgumentException.class,
                () -> netflow(TelemetryProvenance.REAL, EXPORTERS));
        assertThrows(IllegalArgumentException.class,
                () -> syslog(TelemetryProvenance.REAL, EXPORTERS));
    }

    private IpfixCollectorConfig ipfix(
            TelemetryProvenance provenance,
            List<ExporterRegistry.ExporterRegistration> exporters) {
        return new IpfixCollectorConfig(
                true, "127.0.0.1", 4739, 1400, 8, 1, 100,
                Duration.ofMinutes(60), "ipfix-test", "deployment-test",
                "https://central.example", "", "", "", "",
                "spool/ipfix", 4096, "01".repeat(32), exporters, provenance);
    }

    private NetflowV9Config netflow(
            TelemetryProvenance provenance,
            List<ExporterRegistry.ExporterRegistration> exporters) {
        return new NetflowV9Config(
                true, "127.0.0.1", 2055, 1400, 8, 1, 100,
                Duration.ofMinutes(60), "netflow-test", "deployment-test",
                "https://central.example", "", "", "", "",
                "spool/netflow-v9", 4096, "01".repeat(32), exporters,
                provenance);
    }

    private SyslogConfig syslog(
            TelemetryProvenance provenance,
            List<ExporterRegistry.ExporterRegistration> exporters) {
        return new SyslogConfig(
                true, "127.0.0.1", 5514, 8192, 8, 1,
                "syslog-test", "deployment-test", "https://central.example",
                "", "", "", "", "spool/syslog", 4096,
                "01".repeat(32), provenance, exporters);
    }
}
