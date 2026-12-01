package com.cybnexis.detection;

import com.cybnexis.model.Alert;
import com.cybnexis.model.Detection;
import com.cybnexis.model.NetworkEvent;
import com.cybnexis.model.enums.IPStatus;
import com.cybnexis.model.enums.Protocol;
import com.cybnexis.model.enums.Severity;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;

public final class DetectionEngineReliabilityTest {

    private static int assertions;

    private DetectionEngineReliabilityTest() {}

    public static void main(String[] args) throws Exception {
        testEventPersistenceFailureBlocksDetection();
        testDetectionPersistenceFailureRetriesCachedResult();
        testSchedulerCanRestart();
        System.out.println("Detection engine reliability tests passed (" + assertions + " assertions).");
    }

    private static void testEventPersistenceFailureBlocksDetection() {
        AtomicInteger eventAttempts = new AtomicInteger();
        AtomicInteger detectionWrites = new AtomicInteger();
        DetectionEngine engine = new DetectionEngine(event -> {
            if (eventAttempts.incrementAndGet() == 1) throw new SQLException("fixture database unavailable");
            event.setId(1);
            return 1;
        }, detection -> {
            detectionWrites.incrementAndGet();
            detection.setId(1);
            return 1;
        }, DetectionEngineReliabilityTest::createAlert, reputationAccess(), new EventGenerator(EventGenerator.Scenario.MIXED_NORMAL));

        NetworkEvent event = event(1, "NORMAL_TRAFFIC", "ordinary request");
        int[] errors = {0};
        engine.addErrorListener(message -> errors[0]++);
        assertTrue(!engine.processEvent(event), "failed event persistence is not processed");
        assertEquals(0L, engine.getEventsProcessed(), "failed event persistence does not increment success count");
        assertEquals(0, detectionWrites.get(), "detectors do not run before event persistence");
        assertEquals(1, errors[0], "persistence failure is surfaced");

        assertTrue(engine.processEvent(event), "pending event succeeds on retry");
        assertEquals(1L, engine.getEventsProcessed(), "success counted once");
        assertEquals(0, detectionWrites.get(), "non-detection fixture");
    }

    private static void testDetectionPersistenceFailureRetriesCachedResult() {
        AtomicInteger eventWrites = new AtomicInteger();
        AtomicInteger detectionAttempts = new AtomicInteger();
        AtomicInteger alertWrites = new AtomicInteger();
        DetectionEngine engine = new DetectionEngine(event -> {
            eventWrites.incrementAndGet();
            event.setId(12);
            return 12;
        }, detection -> {
            if (detectionAttempts.incrementAndGet() == 1) throw new SQLException("fixture write failure");
            detection.setId(23);
            return 23;
        }, detection -> {
            alertWrites.incrementAndGet();
            Alert alert = new Alert();
            alert.setId(34);
            return alert;
        }, reputationAccess(), new EventGenerator(EventGenerator.Scenario.SQL_INJECTION));

        NetworkEvent event = event(2, "HTTP_REQUEST", "GET /?id=1 UNION SELECT x FROM t--");
        int[] eventNotifications = {0};
        int[] detectionNotifications = {0};
        engine.addEventListener(ignored -> eventNotifications[0]++);
        engine.addDetectionListener(ignored -> detectionNotifications[0]++);

        assertTrue(!engine.processEvent(event), "detection write failure stops processing");
        assertEquals(0L, engine.getEventsProcessed(), "partial event is not reported processed");
        assertEquals(1, eventWrites.get(), "event is not persisted twice");
        assertEquals(1, eventNotifications[0], "persisted event notification sent once");

        assertTrue(engine.processEvent(event), "failed detection is retried");
        assertEquals(1L, engine.getEventsProcessed(), "event completes after retry");
        assertEquals(2, detectionAttempts.get(), "same cached detection is retried");
        assertEquals(1, alertWrites.get(), "alert created after detection persistence");
        assertEquals(1, detectionNotifications[0], "detection notification sent once");
    }

    private static void testSchedulerCanRestart() throws InterruptedException {
        AtomicInteger nextId = new AtomicInteger();
        DetectionEngine engine = new DetectionEngine(event -> {
            long id = nextId.incrementAndGet();
            event.setId(id);
            return id;
        }, detection -> {
            long id = nextId.incrementAndGet();
            detection.setId(id);
            return id;
        }, DetectionEngineReliabilityTest::createAlert, reputationAccess(),
                new EventGenerator(EventGenerator.Scenario.MIXED_NORMAL) {
                    @Override public NetworkEvent generateNext() {
                        return event(1_000 + nextId.get(), "NORMAL_TRAFFIC", "ordinary");
                    }
                });

        engine.start();
        waitForEvents(engine, 1);
        engine.stop();
        long firstRun = engine.getEventsProcessed();
        engine.start();
        waitForEvents(engine, firstRun + 1);
        engine.stop();
        assertTrue(engine.getEventsProcessed() > firstRun, "engine restarts after stop");
        assertTrue(!engine.isRunning(), "engine is stopped after shutdown");
    }

    private static void waitForEvents(DetectionEngine engine, long minimum) throws InterruptedException {
        long deadline = System.currentTimeMillis() + 4_000;
        while (engine.getEventsProcessed() < minimum && System.currentTimeMillis() < deadline) {
            Thread.sleep(25);
        }
        assertTrue(engine.getEventsProcessed() >= minimum, "scheduled engine produced expected event count");
    }

    private static DetectionEngine.ReputationAccess reputationAccess() {
        return new DetectionEngine.ReputationAccess() {
            @Override public IPStatus getStatus(String ip) { return IPStatus.NEUTRAL; }
            @Override public void onDetection(String ip, Detection detection) {}
        };
    }

    private static Alert createAlert(Detection detection) {
        Alert alert = new Alert();
        alert.setId(1);
        return alert;
    }

    private static NetworkEvent event(long id, String type, String detail) {
        NetworkEvent event = new NetworkEvent("198.51.100.20", "10.0.0.1", 50_000, 80,
                Protocol.HTTP, type, detail, "TEST_FIXTURE");
        event.setId(0);
        event.setTimestamp(LocalDateTime.now().plusNanos(id));
        return event;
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
