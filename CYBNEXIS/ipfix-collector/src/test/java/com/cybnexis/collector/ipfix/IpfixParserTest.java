package com.cybnexis.collector.ipfix;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class IpfixParserTest {

    @Test
    void parsesTemplateAndDataSet() {
        byte[] template = templateMessage();
        IpfixParser parser = new IpfixParser(
                new TemplateCache(Duration.ofMinutes(60), 100),
                new IpfixMetrics());
        IpfixParser.IpfixMessage templateOnly = parser.parse(template, "127.0.0.1");
        assertNotNull(templateOnly);
        assertEquals(0, templateOnly.dataRecordCount());

        byte[] data = dataMessage();
        IpfixParser.IpfixMessage dataMessage = parser.parse(data, "127.0.0.1");
        assertEquals(1, dataMessage.dataRecordCount());
        assertTrue(dataMessage.sequenceCountKnown());
        assertEquals(1, dataMessage.records().size());
        NormalizedIpfixEvent event = dataMessage.records().get(0);
        assertEquals("192.0.2.10", event.sourceAddress());
        assertEquals("198.51.100.20", event.destinationAddress());
        assertEquals("TCP", event.protocol());
        assertEquals(12345, event.sourcePort());
        assertEquals(443, event.destinationPort());
    }

    @Test
    void assignsDistinctSequenceIdentityToRepeatedRecords() {
        IpfixParser parser = new IpfixParser(
                new TemplateCache(Duration.ofMinutes(60), 100),
                new IpfixMetrics());
        assertNotNull(parser.parse(templateMessage(), "127.0.0.1"));

        ByteBuffer buffer = ByteBuffer.allocate(62).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 10).putShort((short) 62)
                .putInt(1700000000).putInt(0).putInt(123);
        buffer.putShort((short) 256).putShort((short) 46);
        for (int i = 0; i < 2; i++) {
            buffer.put(new byte[] {(byte) 192, 0, 2, 10});
            buffer.put(new byte[] {(byte) 198, 51, 100, 20});
            buffer.putShort((short) 12345).putShort((short) 443);
            buffer.put((byte) 6).putLong(12);
        }

        IpfixParser.IpfixMessage message = parser.parse(buffer.array(), "127.0.0.1");
        assertNotNull(message);
        assertEquals(2, message.dataRecordCount());
        assertEquals(2, message.records().size());
        assertEquals(0, message.records().get(0).sequenceNumber());
        assertEquals(1, message.records().get(1).sequenceNumber());
        assertNotEquals(
                message.records().get(0).eventId(),
                message.records().get(1).eventId());
    }

    @Test
    void rejectsInvalidVersionAndLength() {
        IpfixMetrics metrics = new IpfixMetrics();
        IpfixParser parser = new IpfixParser(
                new TemplateCache(Duration.ofMinutes(60), 100), metrics);
        byte[] invalidVersion = templateMessage();
        invalidVersion[0] = 0;
        invalidVersion[1] = 9;
        assertNull(parser.parse(invalidVersion, "127.0.0.1"));

        byte[] shortMessage = new byte[15];
        assertNull(parser.parse(shortMessage, "127.0.0.1"));
        assertTrue(metrics.malformedMessages.get() >= 2);
    }

    @Test
    void rejectsTruncatedSetHeaderInvalidSetLengthAndMultipleSetPartialAcceptance() {
        IpfixMetrics metrics = new IpfixMetrics();
        IpfixParser parser = new IpfixParser(
                new TemplateCache(Duration.ofMinutes(60), 100), metrics);

        byte[] truncatedHeader = new byte[18];
        ByteBuffer.wrap(truncatedHeader).order(ByteOrder.BIG_ENDIAN)
                .putShort((short) 10).putShort((short) 18)
                .putInt(1700000000).putInt(1).putInt(123);
        truncatedHeader[16] = 0;
        truncatedHeader[17] = 2;
        assertNull(parser.parse(truncatedHeader, "127.0.0.1"));

        byte[] invalidLength = templateMessage();
        invalidLength[18] = 0;
        invalidLength[19] = 3;
        assertNull(parser.parse(invalidLength, "127.0.0.1"));

        byte[] validTemplate = templateMessage();
        ByteBuffer mixed = ByteBuffer.allocate(validTemplate.length + 4)
                .order(ByteOrder.BIG_ENDIAN);
        byte[] first = validTemplate.clone();
        first[2] = 0;
        first[3] = 52;
        mixed.put(first);
        mixed.putShort((short) 256).putShort((short) 3);
        assertNull(parser.parse(mixed.array(), "127.0.0.1"));
    }

    @Test
    void malformedRecordAfterValidRecordRejectsWholeMessage() {
        IpfixMetrics metrics = new IpfixMetrics();
        TemplateCache cache = new TemplateCache(Duration.ofMinutes(60), 100);
        IpfixParser parser = new IpfixParser(cache, metrics);
        assertNotNull(parser.parse(templateMessage(), "127.0.0.1"));

        ByteBuffer buffer = ByteBuffer.allocate(53).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 10).putShort((short) 53)
                .putInt(1700000000).putInt(9).putInt(123);
        buffer.putShort((short) 256).putShort((short) 37);
        buffer.put(new byte[] {(byte) 192, 0, 2, 10});
        buffer.put(new byte[] {(byte) 198, 51, 100, 20});
        buffer.putShort((short) 12345).putShort((short) 443);
        buffer.put((byte) 6).putLong(12);
        buffer.put(new byte[12]);

        assertNull(parser.parse(buffer.array(), "127.0.0.1"));
        assertTrue(metrics.malformedMessages.get() > 0);
        assertEquals(0, metrics.decodedRecords.get());
        assertNotNull(parser.parse(dataMessage(), "127.0.0.1"));
        assertEquals(1, metrics.decodedRecords.get());
    }

    @Test
    void rejectsUnknownTemplateDataSet() {
        IpfixMetrics metrics = new IpfixMetrics();
        IpfixParser parser = new IpfixParser(
                new TemplateCache(Duration.ofMinutes(60), 100), metrics);
        byte[] data = dataMessage();
        IpfixParser.IpfixMessage message = parser.parse(data, "127.0.0.1");
        assertNull(message);
        assertEquals(1, metrics.unknownTemplates.get());
    }

    @Test
    void parsesVariableLengthField() {
        byte[] datagram = variableTemplateMessage();
        IpfixMetrics metrics = new IpfixMetrics();
        IpfixParser parser = new IpfixParser(
                new TemplateCache(Duration.ofMinutes(60), 100), metrics);
        assertNotNull(parser.parse(datagram, "127.0.0.1"));
        assertEquals(1, metrics.templateMessages.get());
    }

    @Test
    void optionsTemplateAndTemplateIsolationAreTracked() {
        IpfixMetrics metrics = new IpfixMetrics();
        TemplateCache cache = new TemplateCache(Duration.ofMinutes(60), 100);
        IpfixParser parser = new IpfixParser(cache, metrics);
        ByteBuffer buffer = ByteBuffer.allocate(34).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 10).putShort((short) 34)
                .putInt(1700000000).putInt(9).putInt(456);
        buffer.putShort((short) 3).putShort((short) 18);
        buffer.putShort((short) 300).putShort((short) 2);
        buffer.putShort((short) 1);
        buffer.putShort((short) 1).putShort((short) 4);
        buffer.putShort((short) 149).putShort((short) 4);
        assertNotNull(parser.parse(buffer.array(), "192.0.2.20"));
        assertNotNull(cache.get(new ExporterKey("192.0.2.20", 456), 300));
        assertNull(cache.get(new ExporterKey("192.0.2.21", 456), 300));
    }

    @Test
    void templateCacheExpiresAndWithdraws() {
        TemplateCache cache = new TemplateCache(Duration.ofMillis(1), 100);
        IpfixTemplate template = new IpfixTemplate(
                256, java.util.List.of(
                        new IpfixField(8, 4, false, 0)),
                java.time.Instant.now().minusSeconds(1), false);
        ExporterKey key = new ExporterKey("192.0.2.30", 1);
        cache.put(key, template);
        assertNull(cache.get(key, 256));
        cache.put(key, new IpfixTemplate(
                256, java.util.List.of(
                        new IpfixField(8, 4, false, 0)),
                java.time.Instant.now(), false));
        cache.withdraw(key, 256);
        assertNull(cache.get(key, 256));
    }

    @Test
    void templateCacheEvictsAtExporterAndTemplateCapacity() {
        TemplateCache cache = new TemplateCache(
                Duration.ofMinutes(60), 1, 2);
        ExporterKey first = new ExporterKey("192.0.2.40", 1);
        ExporterKey second = new ExporterKey("192.0.2.41", 1);
        ExporterKey third = new ExporterKey("192.0.2.42", 1);
        IpfixTemplate template = new IpfixTemplate(
                256, java.util.List.of(new IpfixField(8, 4, false, 0)),
                Instant.now(), false);
        cache.put(first, template);
        cache.put(second, template);
        assertThrows(IllegalStateException.class,
                () -> cache.put(third, template));
        assertEquals(2, cache.size());
    }

    @Test
    void optionsTemplateDataRecordsAdvanceSequenceCount() {
        IpfixMetrics metrics = new IpfixMetrics();
        TemplateCache cache = new TemplateCache(Duration.ofMinutes(60), 100);
        IpfixParser parser = new IpfixParser(cache, metrics);
        ByteBuffer template = ByteBuffer.allocate(34).order(ByteOrder.BIG_ENDIAN);
        template.putShort((short) 10).putShort((short) 34)
                .putInt(1700000000).putInt(9).putInt(456);
        template.putShort((short) 3).putShort((short) 18);
        template.putShort((short) 300).putShort((short) 2);
        template.putShort((short) 1);
        template.putShort((short) 1).putShort((short) 4);
        template.putShort((short) 149).putShort((short) 4);
        assertNotNull(parser.parse(template.array(), "192.0.2.50"));

        ByteBuffer data = ByteBuffer.allocate(36).order(ByteOrder.BIG_ENDIAN);
        data.putShort((short) 10).putShort((short) 36)
                .putInt(1700000000).putInt(100).putInt(456);
        data.putShort((short) 300).putShort((short) 20);
        data.putInt(1).putInt(2).putInt(3).putInt(4);
        IpfixParser.IpfixMessage message =
                parser.parse(data.array(), "192.0.2.50");
        assertNotNull(message);
        assertEquals(2, message.dataRecordCount());
        assertTrue(message.sequenceCountKnown());
    }

    @Test
    void exportTimeAndResetIdentityPreventDedupCollision() {
        IpfixMetrics metrics = new IpfixMetrics();
        IpfixParser parser = new IpfixParser(
                new TemplateCache(Duration.ofMinutes(60), 100), metrics);
        assertNotNull(parser.parse(templateMessage(), "127.0.0.1"));
        IpfixParser.IpfixMessage first =
                parser.parse(dataMessage(), "127.0.0.1");
        assertNotNull(first);

        byte[] reset = dataMessage();
        ByteBuffer.wrap(reset).putInt(4, 1700000001);
        ByteBuffer.wrap(reset).putInt(8, 0);
        IpfixParser.IpfixMessage resetMessage =
                parser.parse(reset, "127.0.0.1");
        assertNotNull(resetMessage);

        assertEquals(1700000000L, first.exportTime());
        assertEquals(1700000001L, resetMessage.exportTime());
        assertNotEquals(first.records().get(0).eventId(),
                resetMessage.records().get(0).eventId());
        assertTrue(first.records().get(0).eventId()
                .equals(parser.parse(dataMessage(), "127.0.0.1")
                        .records().get(0).eventId()));
    }

    private byte[] templateMessage() {
        ByteBuffer buffer = ByteBuffer.allocate(48).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 10).putShort((short) 48)
                .putInt(1700000000).putInt(7).putInt(123);
        buffer.putShort((short) 2).putShort((short) 32);
        buffer.putShort((short) 256).putShort((short) 6);
        buffer.putShort((short) 8).putShort((short) 4);
        buffer.putShort((short) 12).putShort((short) 4);
        buffer.putShort((short) 7).putShort((short) 2);
        buffer.putShort((short) 11).putShort((short) 2);
        buffer.putShort((short) 4).putShort((short) 1);
        buffer.putShort((short) 2).putShort((short) 8);
        return buffer.array();
    }

    private byte[] dataMessage() {
        ByteBuffer buffer = ByteBuffer.allocate(41).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 10).putShort((short) 41)
                .putInt(1700000000).putInt(8).putInt(123);
        buffer.putShort((short) 256).putShort((short) 25);
        buffer.put((byte) 192).put((byte) 0).put((byte) 2).put((byte) 10);
        buffer.put((byte) 198).put((byte) 51).put((byte) 100).put((byte) 20);
        buffer.putShort((short) 12345).putShort((short) 443).put((byte) 6);
        buffer.putLong(12);
        return buffer.array();
    }

    private byte[] variableTemplateMessage() {
        ByteBuffer buffer = ByteBuffer.allocate(28).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 10).putShort((short) 28)
                .putInt(1700000000).putInt(1).putInt(1);
        buffer.putShort((short) 2).putShort((short) 12);
        buffer.putShort((short) 256).putShort((short) 1);
        buffer.putShort((short) 8).putShort((short) 65535);
        return buffer.array();
    }
}
