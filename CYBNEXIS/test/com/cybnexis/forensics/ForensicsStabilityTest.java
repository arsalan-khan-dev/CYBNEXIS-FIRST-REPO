package com.cybnexis.forensics;

import com.cybnexis.model.Evidence;
import com.cybnexis.model.User;
import com.cybnexis.repository.EvidenceRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.List;

public final class ForensicsStabilityTest {

    private static int assertions;

    private ForensicsStabilityTest() {}

    public static void main(String[] args) throws Exception {
        run();
    }

    public static void run() throws Exception {
        assertions = 0;
        IntegrityVerifier verifier = new IntegrityVerifier();
        check(verifier.verifyDetailed(null) == IntegrityVerifier.VerificationResult.FAIL_FILE_NOT_FOUND,
                "null evidence is handled");

        Evidence noHash = new Evidence();
        noHash.setSha256Hash(" ");
        check(verifier.verifyDetailed(noHash) == IntegrityVerifier.VerificationResult.FAIL_NO_HASH_STORED,
                "missing hash is detected");

        Path workDirectory = Path.of("build", "test-work", "forensics");
        Files.createDirectories(workDirectory);
        Path file = workDirectory.resolve("evidence-integrity.txt");
        try {
            Files.writeString(file, "integrity fixture", StandardCharsets.UTF_8);
            Evidence evidence = new Evidence();
            evidence.setFilePath(file.toString());
            evidence.setSha256Hash(com.cybnexis.util.HashUtil.sha256File(file.toFile()));
            check(verifier.verifyDetailed(evidence) == IntegrityVerifier.VerificationResult.PASS,
                    "matching evidence hash verifies");
            evidence.setSha256Hash("0000000000000000000000000000000000000000000000000000000000000000");
            check(verifier.verifyDetailed(evidence) == IntegrityVerifier.VerificationResult.FAIL_HASH_MISMATCH,
                    "changed evidence hash is detected");
        } finally {
            Files.deleteIfExists(file);
        }

        TimelineBuilder timeline = new TimelineBuilder();
        expectIllegalArgument(() -> timeline.pushStep(" "),
                "blank investigation step");
        expectIllegalArgument(() -> timeline.pushStep("x".repeat(2001)),
                "oversized investigation step");
        timeline.pushStep("Preserve source logs");
        check(timeline.build(null, null).size() == 1,
                "timeline handles missing evidence and event lists");

        Evidence missingTimeFirst = new Evidence();
        missingTimeFirst.setTitle("first missing-time evidence");
        missingTimeFirst.setCollectedAt(null);
        Evidence missingTimeSecond = new Evidence();
        missingTimeSecond.setTitle("second missing-time evidence");
        missingTimeSecond.setCollectedAt(null);
        List<TimelineBuilder.TimelineEntry> timelineEntries = timeline.build(
                List.of(missingTimeFirst, missingTimeSecond), List.of());
        check(timelineEntries.get(0).summary.contains("first missing-time evidence")
                        && timelineEntries.get(1).summary.contains("second missing-time evidence"),
                "timeline comparator preserves stable order for equal null timestamps");

        Path evidenceDirectory = workDirectory.resolve("collected");
        Files.createDirectories(evidenceDirectory);
        try {
            EvidenceCollector collector = new EvidenceCollector(evidenceDirectory.toString());
            FakeEvidenceRepository repository = new FakeEvidenceRepository();
            Evidence collected = collector.collectText("fixture evidence", 42, "Evidence fixture",
                    "Test description", new User(), repository);
            check(collected.getId() == 77, "evidence repository assigns a generated ID");
            check(Files.exists(Path.of(collected.getFilePath())),
                    "evidence file remains after database registration");
            check(!new java.io.File(collected.getFilePath()).canWrite(),
                    "collected evidence file is read-only");
            java.io.File collectedFile = new java.io.File(collected.getFilePath());
            collectedFile.setWritable(true);
            Files.deleteIfExists(collectedFile.toPath());
        } finally {
            Files.deleteIfExists(evidenceDirectory);
        }
        Files.deleteIfExists(file);
        Files.deleteIfExists(workDirectory);

        System.out.println("Forensics stability tests passed (" + assertions + " assertions).");
    }

    private static void expectIllegalArgument(ThrowingAction action, String message) {
        assertions++;
        try {
            action.run();
            throw new AssertionError(message);
        } catch (IllegalArgumentException expected) {
            // expected
        } catch (Exception ex) {
            throw new AssertionError(message, ex);
        }
    }

    private static void check(boolean condition, String message) {
        assertions++;
        if (!condition) throw new AssertionError(message);
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws Exception;
    }

    private static final class FakeEvidenceRepository extends EvidenceRepository {
        @Override
        public long save(Evidence evidence) {
            evidence.setId(77);
            return 77;
        }
    }
}
