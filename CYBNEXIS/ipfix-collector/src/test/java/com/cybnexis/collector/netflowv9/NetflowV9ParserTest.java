package com.cybnexis.collector.netflowv9;

import com.cybnexis.collector.ipfix.IpfixMetrics;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.time.Duration;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

class NetflowV9ParserTest {

    private NetflowV9Parser parser(IpfixMetrics metrics) {
        return new NetflowV9Parser(
                new NetflowV9TemplateCache(Duration.ofMinutes(60), 100, 100),
                metrics);
    }

    @Test
    void parsesValidHeaderTemplateAndData() {
        IpfixMetrics metrics = new IpfixMetrics();
        NetflowV9Parser parser = parser(metrics);
        assertNotNull(parser.parse(templatePacket(), "192.0.2.10"));
        NetflowV9Parser.NetflowV9Message message =
                parser.parse(dataPacket(100, 1700000000), "192.0.2.10");
        assertNotNull(message);
        assertEquals(123, message.sourceId());
        assertEquals(100, message.sequence());
        assertEquals(1, message.records().size());
        assertEquals("192.0.2.10", message.records().get(0).sourceAddress());
        assertEquals("198.51.100.20", message.records().get(0).destinationAddress());
        assertEquals("TCP", message.records().get(0).protocol());
    }

    @Test
    void validatesHeaderCountForTemplateAndDataRecords() {
        IpfixMetrics metrics = new IpfixMetrics();
        NetflowV9Parser parser = parser(metrics);
        assertNotNull(parser.parse(templatePacket(), "192.0.2.10"));

        assertNotNull(parser.parse(dataPacket(100, 1700000000),
                "192.0.2.10"));
        assertNull(parser.parse(dataPacketWithRecords(1, 2, 101),
                "192.0.2.10"));
        assertNull(parser.parse(dataPacketWithRecords(3, 2, 102),
                "192.0.2.10"));
        assertEquals(1, metrics.decodedRecords.get());
    }

    @Test
    void countsTemplateAndOptionsTemplateRecordsNotFlowSets() {
        IpfixMetrics metrics = new IpfixMetrics();
        NetflowV9Parser parser = parser(metrics);
        assertNotNull(parser.parse(templatePacket(), "192.0.2.10"));
        assertNotNull(parser.parse(optionsTemplatePacket(1), "192.0.2.10"));
        assertNull(parser.parse(optionsTemplatePacket(2), "192.0.2.10"));
        assertEquals(1, metrics.templateMessages.get());
    }

    @Test
    void countsRecordsAcrossMultipleFlowSetsAndRejectsMismatchedTemplateCount() {
        IpfixMetrics metrics = new IpfixMetrics();
        NetflowV9Parser parser = parser(metrics);
        byte[] combined = templateAndDataPacket(2);
        NetflowV9Parser.NetflowV9Message message =
                parser.parse(combined, "192.0.2.10");
        assertNotNull(message);
        assertEquals(1, message.dataRecordCount());
        assertEquals(1, message.records().size());

        NetflowV9Parser mismatchParser = parser(new IpfixMetrics());
        assertNull(mismatchParser.parse(templateAndDataPacket(1), "192.0.2.11"));
        assertNull(mismatchParser.parse(dataPacket(100, 1700000000),
                "192.0.2.11"));
    }

    @Test
    void rejectsInvalidHeaderShortPacketAndOversizedSet() {
        IpfixMetrics metrics = new IpfixMetrics();
        NetflowV9Parser parser = parser(metrics);
        byte[] invalid = templatePacket();
        invalid[0] = 0;
        invalid[1] = 8;
        assertNull(parser.parse(invalid, "192.0.2.10"));
        assertNull(parser.parse(new byte[19], "192.0.2.10"));
        byte[] oversized = templatePacket();
        ByteBuffer.wrap(oversized).putShort(22, (short) 0xffff);
        assertNull(parser.parse(oversized, "192.0.2.10"));
    }

    @Test
    void rejectsUnknownTemplateAndMalformedDataRecord() {
        IpfixMetrics metrics = new IpfixMetrics();
        NetflowV9Parser parser = parser(metrics);
        assertNull(parser.parse(dataPacket(1, 1700000000), "192.0.2.10"));
        assertEquals(1, metrics.unknownTemplates.get());

        parser.parse(templatePacket(), "192.0.2.11");
        byte[] malformed = dataPacket(2, 1700000000);
        ByteBuffer.wrap(malformed).putShort(22, (short) 3);
        assertNull(parser.parse(malformed, "192.0.2.11"));
    }

    @Test
    void malformedLaterFlowSetDoesNotCommitEarlierTemplateOrDecodedRecord() {
        IpfixMetrics metrics = new IpfixMetrics();
        NetflowV9Parser parser = parser(metrics);
        assertNull(parser.parse(templateThenMalformedData(), "192.0.2.10"));
        assertNull(parser.parse(dataPacket(100, 1700000000), "192.0.2.10"));
        assertEquals(0, metrics.templateMessages.get());
        assertEquals(0, metrics.decodedRecords.get());
    }

    @Test
    void malformedLaterFlowSetDoesNotCountEarlierDecodedRecord() {
        IpfixMetrics metrics = new IpfixMetrics();
        NetflowV9Parser parser = parser(metrics);
        assertNotNull(parser.parse(templatePacket(), "192.0.2.10"));

        assertNull(parser.parse(
                appendMalformedTemplateFlowSet(dataPacket(100, 1700000000)),
                "192.0.2.10"));

        assertEquals(0, metrics.decodedRecords.get());
        assertNotNull(parser.parse(dataPacket(101, 1700000000), "192.0.2.10"));
        assertEquals(1, metrics.decodedRecords.get());
    }

    @Test
    void malformedTemplateReplacementDoesNotReplaceCachedTemplate() {
        IpfixMetrics metrics = new IpfixMetrics();
        NetflowV9Parser parser = parser(metrics);
        assertNotNull(parser.parse(templatePacket(), "192.0.2.10"));

        byte[] replacement = templatePacket();
        replacement[30] = (byte) 0xff;
        replacement[31] = (byte) 0xff;
        assertNull(parser.parse(
                appendMalformedTemplateFlowSet(replacement), "192.0.2.10"));
        assertEquals(1, parser.parse(
                dataPacket(101, 1700000000), "192.0.2.10").records().size());
    }

    @Test
    void templateReplacementAndWithdrawal() {
        NetflowV9TemplateCache cache = new NetflowV9TemplateCache(
                Duration.ofMinutes(60), 100, 100);
        NetflowV9Key key = new NetflowV9Key("192.0.2.10", 123);
        cache.put(key, new NetflowV9Template(
                256, java.util.List.of(
                        new NetflowV9Field(8, 4),
                        new NetflowV9Field(12, 4)), java.time.Instant.now()));
        assertNotNull(cache.get(key, 256));
        cache.withdraw(key, 256);
        assertNull(cache.get(key, 256));
    }

    @Test
    void sequenceTrackerHandlesProgressGapWrapAndReset() {
        NetflowV9SequenceTracker tracker =
                new NetflowV9SequenceTracker(Duration.ofHours(24), 100);
        NetflowV9Key key = new NetflowV9Key("192.0.2.10", 123);
        assertEquals("NORMAL", tracker.classify(key, 100).status());
        assertEquals("GAP", tracker.classify(key, 103).status());
        assertEquals("OUT_OF_ORDER_OR_RESTART",
                tracker.classify(key, 1).status());
        assertEquals("NORMAL", tracker.classify(key, 2).status());
    }

    private byte[] templatePacket() {
        ByteBuffer buffer = ByteBuffer.allocate(52).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 9).putShort((short) 1)
                .putInt(1000).putInt(1700000000)
                .putInt(99).putInt(123);
        buffer.putShort((short) 0).putShort((short) 32);
        buffer.putShort((short) 256).putShort((short) 6);
        buffer.putShort((short) 8).putShort((short) 4);
        buffer.putShort((short) 12).putShort((short) 4);
        buffer.putShort((short) 7).putShort((short) 2);
        buffer.putShort((short) 11).putShort((short) 2);
        buffer.putShort((short) 4).putShort((short) 1);
        buffer.putShort((short) 2).putShort((short) 4);
        return buffer.array();
    }

    private byte[] dataPacket(int sequence, int unixSeconds) {
        ByteBuffer buffer = ByteBuffer.allocate(41).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 9).putShort((short) 1)
                .putInt(1000).putInt(unixSeconds)
                .putInt(sequence).putInt(123);
        buffer.putShort((short) 256).putShort((short) 21);
        buffer.put(new byte[] {(byte) 192, 0, 2, 10});
        buffer.put(new byte[] {(byte) 198, 51, 100, 20});
        buffer.putShort((short) 12345).putShort((short) 443);
        buffer.put((byte) 6).putInt(12);
        return buffer.array();
    }

    private byte[] dataPacketWithRecords(
            int declaredCount, int recordCount, int sequence) {
        ByteBuffer buffer = ByteBuffer.allocate(24 + (17 * recordCount))
                .order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 9).putShort((short) declaredCount)
                .putInt(1000).putInt(1700000000)
                .putInt(sequence).putInt(123);
        buffer.putShort((short) 256).putShort((short) (4 + 17 * recordCount));
        for (int i = 0; i < recordCount; i++) {
            buffer.put(new byte[] {(byte) 192, 0, 2, 10});
            buffer.put(new byte[] {(byte) 198, 51, 100, 20});
            buffer.putShort((short) 12345).putShort((short) 443);
            buffer.put((byte) 6).putInt(12);
        }
        return buffer.array();
    }

    private byte[] optionsTemplatePacket(int declaredCount) {
        ByteBuffer buffer = ByteBuffer.allocate(38).order(ByteOrder.BIG_ENDIAN);
        buffer.putShort((short) 9).putShort((short) declaredCount)
                .putInt(1000).putInt(1700000000)
                .putInt(99).putInt(123);
        buffer.putShort((short) 1).putShort((short) 18);
        buffer.putShort((short) 300).putShort((short) 4).putShort((short) 4);
        buffer.putShort((short) 1).putShort((short) 4);
        buffer.putShort((short) 2).putShort((short) 4);
        return buffer.array();
    }

    private byte[] templateAndDataPacket(int declaredCount) {
        byte[] template = templatePacket();
        byte[] data = dataPacket(100, 1700000000);
        byte[] packet = new byte[template.length + data.length - 20];
        System.arraycopy(template, 0, packet, 0, template.length);
        System.arraycopy(data, 20, packet, template.length,
                data.length - 20);
        ByteBuffer.wrap(packet).order(ByteOrder.BIG_ENDIAN)
                .putShort(2, (short) declaredCount);
        return packet;
    }

    private byte[] templateThenMalformedData() {
        byte[] template = templatePacket();
        byte[] packet = Arrays.copyOf(template, template.length + 5);
        ByteBuffer.wrap(packet, template.length, 5).order(ByteOrder.BIG_ENDIAN)
                .putShort((short) 256).putShort((short) 5).put((byte) 0xc0);
        return packet;
    }

    private byte[] appendMalformedTemplateFlowSet(byte[] validData) {
        byte[] packet = Arrays.copyOf(validData, validData.length + 5);
        ByteBuffer.wrap(packet, validData.length, 5).order(ByteOrder.BIG_ENDIAN)
                .putShort((short) 0).putShort((short) 5).put((byte) 0);
        return packet;
    }

}
