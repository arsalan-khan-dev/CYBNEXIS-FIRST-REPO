package com.cybnexis.collector.syslog;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class SyslogParserTest {
    private final SyslogParser parser = new SyslogParser(8192);

    @Test
    void parsesHeaderPriorityTimestampStructuredDataAndUtf8Message() {
        String datagram = "<165>1 2023-10-11T22:14:15.003Z host.example app 123 ID47 "
                + "[meta sequenceId=\"1\" escaped=\"quote\\\"and\\]slash\\\\\"]"
                + "[other x=\"y\"] message π";

        SyslogParser.ParsedMessage message =
                parser.parse(datagram.getBytes(StandardCharsets.UTF_8));

        assertEquals(165, message.priority());
        assertEquals(20, message.facility());
        assertEquals(5, message.severity());
        assertEquals(Instant.parse("2023-10-11T22:14:15.003Z"), message.occurredAt());
        assertEquals("host.example", message.hostname());
        assertEquals("app", message.appName());
        assertEquals("123", message.procId());
        assertEquals("ID47", message.msgId());
        assertEquals(2, message.structuredData().size());
        assertEquals("quote\"and]slash\\",
                message.structuredData().get(0).parameters().get("escaped"));
        assertEquals("message π", message.message());
        assertEquals(Instant.parse("2023-10-11T20:14:15Z"), parser.parse(
                "<13>1 2023-10-11T22:14:15+02:00 host app 1 id - offset"
                        .getBytes(StandardCharsets.UTF_8)).occurredAt());
    }

    @Test
    void acceptsNilFieldsAndEmptyMessage() {
        SyslogParser.ParsedMessage message =
                parser.parse("<0>1 - - - - - -".getBytes(StandardCharsets.UTF_8));

        assertEquals(0, message.facility());
        assertEquals(0, message.severity());
        assertNull(message.occurredAt());
        assertNull(message.hostname());
        assertNull(message.appName());
        assertNull(message.procId());
        assertNull(message.msgId());
        assertTrue(message.structuredData().isEmpty());
        assertEquals("", message.message());
    }

    @Test
    void acceptsPriorityUpperBoundaryAndRejectsOutOfRangeValues() {
        SyslogParser.ParsedMessage maximum = parser.parse(
                "<191>1 - - - - - -".getBytes(StandardCharsets.UTF_8));
        assertEquals(191, maximum.priority());
        assertEquals(23, maximum.facility());
        assertEquals(7, maximum.severity());
        for (String priority : new String[] {"192", "999", "1000", "-1", "x"}) {
            assertThrows(IllegalArgumentException.class, () ->
                    parser.parse(("<" + priority + ">1 - - - - - -")
                            .getBytes(StandardCharsets.UTF_8)));
        }
    }

    @Test
    void rejectsMalformedFieldsTimestampsAndStructuredDataAtomically() {
        for (String datagram : new String[] {
                "<13>2 - - - - - - unsupported",
                "<13>1 2023-02-30T12:00:00Z host app 1 id - message",
                "<13>1 2023-01-01 host app 1 id - message",
                "<13>1 - host app 1 id",
                "<13>1 - host app 1 id [sd a=\"bad\\q\"] message",
                "<13>1 - host app 1 id [sd a=\"x\" a=\"y\"] message",
                "<13>1 - host app 1 id [sd a=\"unterminated] message"
        }) {
            assertThrows(IllegalArgumentException.class, () ->
                    parser.parse(datagram.getBytes(StandardCharsets.UTF_8)), datagram);
        }
    }

    @Test
    void rejectsInvalidUtf8EmptyAndOversizedDatagrams() {
        byte[] invalidUtf8 = "<13>1 - host app 1 id - ".getBytes(StandardCharsets.UTF_8);
        byte[] withInvalidTail = java.util.Arrays.copyOf(
                invalidUtf8, invalidUtf8.length + 1);
        withInvalidTail[withInvalidTail.length - 1] = (byte) 0xff;
        assertThrows(IllegalArgumentException.class, () -> parser.parse(withInvalidTail));
        assertThrows(IllegalArgumentException.class, () -> parser.parse(new byte[0]));
        assertThrows(IllegalArgumentException.class,
                () -> new SyslogParser(8).parse(new byte[9]));
    }

    @Test
    void rejectsInvalidDatagramLimit() {
        assertThrows(IllegalArgumentException.class, () -> new SyslogParser(0));
        assertThrows(IllegalArgumentException.class, () -> new SyslogParser(8193));
    }
}
