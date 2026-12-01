package com.cybnexis.collector.ipfix;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SpoolProcessWorker {
    private SpoolProcessWorker() {}

    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "admit" -> admit(args);
            case "write-many" -> writeMany(args);
            case "hold-lock" -> holdLock(args);
            case "hold-temp" -> holdTemporaryWrite(args);
            case "ack" -> acknowledge(args);
            case "replay" -> replay(args);
            default -> throw new IllegalArgumentException("Unknown worker operation.");
        }
    }

    private static void admit(String[] args) throws Exception {
        awaitGate(Path.of(args[5]));
        EncryptedSpool spool = spool(args[1], args[2], Long.parseLong(args[3]));
        try {
            spool.enqueue(args[4], "x");
            System.out.println("ADMITTED");
        } catch (EncryptedSpool.CapacityExceededException ex) {
            System.out.println("CAPACITY");
        }
    }

    private static void writeMany(String[] args) throws Exception {
        awaitGate(Path.of(args[5]));
        EncryptedSpool spool = spool(args[1], args[2], Long.parseLong(args[3]));
        int count = Integer.parseInt(args[4]);
        for (int i = 0; i < count; i++) {
            spool.enqueue(args[6] + "-" + i, "payload-" + i);
        }
        System.out.println("WROTE " + count);
    }

    private static void holdLock(String[] args) throws Exception {
        Path lockFile = Path.of(args[1]).resolve(".cybnexis-spool.lock");
        Path ready = Path.of(args[2]);
        try (FileChannel channel = FileChannel.open(lockFile,
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var lock = channel.lock()) {
            Files.createFile(ready);
            Thread.sleep(60_000);
        }
    }

    private static void holdTemporaryWrite(String[] args) throws Exception {
        Path ready = Path.of(args[4]);
        EncryptedSpool spool = new EncryptedSpool(
                args[1], args[2], Long.parseLong(args[3]),
                (key, json) -> new byte[64],
                (temporary, record) -> {
                    Files.write(temporary, record);
                    Files.createFile(ready);
                    try {
                        Thread.sleep(60_000);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                        throw new IOException("test writer interrupted", ex);
                    }
                },
                (temporary, target) -> Files.move(temporary, target));
        spool.enqueue("crash-during-write", "ignored");
    }

    private static void acknowledge(String[] args) throws Exception {
        spool(args[1], args[2], Long.parseLong(args[3])).acknowledge(args[4]);
        System.out.println("ACKNOWLEDGED");
    }

    private static void replay(String[] args) throws Exception {
        EncryptedSpool spool = spool(args[1], args[2], Long.parseLong(args[3]));
        IpfixCollectorConfig config = new IpfixCollectorConfig(
                true, "127.0.0.1", 4739, 65535, 10, 1, 100,
                Duration.ofMinutes(60), "process-test", "process-deployment",
                args[4], args[5], args[6], args[7], args[8], args[1],
                Long.parseLong(args[3]), args[2], List.of());
        var result = spool.replay(new CentralIngestionClient(config));
        System.out.println("REPLAYED " + result.replayed());
    }

    private static EncryptedSpool spool(
            String directory, String key, long maxBytes) throws Exception {
        return new EncryptedSpool(directory, key, maxBytes);
    }

    private static void awaitGate(Path gate) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (!Files.exists(gate) && System.nanoTime() < deadline) {
            Thread.sleep(10);
        }
        if (!Files.exists(gate)) throw new IllegalStateException("Start gate timed out.");
    }
}
