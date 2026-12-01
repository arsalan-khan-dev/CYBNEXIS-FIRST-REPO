package com.cybnexis.collector.ipfix;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExporterRegistryTest {
    @Test
    void allowsOnlyConfiguredCidr() {
        ExporterRegistry registry = new ExporterRegistry(List.of(
                new ExporterRegistry.ExporterRegistration("192.0.2.0/24", true)));
        assertTrue(registry.permits("192.0.2.25"));
        assertFalse(registry.permits("198.51.100.25"));
    }

    @Test
    void disabledExporterIsRejected() {
        ExporterRegistry registry = new ExporterRegistry(List.of(
                new ExporterRegistry.ExporterRegistration("127.0.0.0/8", false)));
        assertFalse(registry.permits("127.0.0.1"));
    }

    @Test
    void acceptsNumericIpv6CidrsAndScopedSourceAddresses() {
        ExporterRegistry registry = new ExporterRegistry(List.of(
                new ExporterRegistry.ExporterRegistration("2001:db8::/32", true),
                new ExporterRegistry.ExporterRegistration("fe80::/10", true)));

        assertTrue(registry.permits("2001:db8::25"));
        assertTrue(registry.permits("fe80::25%12"));
        assertFalse(registry.permits("2001:db9::25"));
    }

    @Test
    void rejectsHostnamesAndOutOfRangePrefixes() {
        assertThrows(IllegalArgumentException.class, () ->
                new ExporterRegistry.ExporterRegistration("collector.invalid/32", true));
        assertThrows(IllegalArgumentException.class, () ->
                new ExporterRegistry.ExporterRegistration("192.0.2.0/33", true));
        assertThrows(IllegalArgumentException.class, () ->
                new ExporterRegistry.ExporterRegistration("2001:db8::/129", true));

        ExporterRegistry registry = new ExporterRegistry(List.of(
                new ExporterRegistry.ExporterRegistration("192.0.2.0/24", true)));
        assertFalse(registry.permits("collector.invalid"));
    }
}
