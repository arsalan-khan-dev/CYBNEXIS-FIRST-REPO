package com.cybnexis.service.event;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Component
public class DeterministicDetectionRules implements DetectionRule {

    @Override
    public List<RuleDetection> evaluate(CentralEvent event) {
        List<RuleDetection> detections = new ArrayList<>();
        String type = event.eventType() == null ? "" : event.eventType().toUpperCase(Locale.ROOT);
        if ("FAILED_LOGIN".equals(type)) {
            detections.add(new RuleDetection(
                    "FAILED_LOGIN",
                    "MEDIUM",
                    55,
                    "eventType=FAILED_LOGIN",
                    "Potential failed-authentication activity requires analyst review."));
        }
        if ("PORT_PROBE".equals(type) || "PORT_SCAN".equals(type)) {
            detections.add(new RuleDetection(
                    "PORT_PROBE",
                    "MEDIUM",
                    60,
                    "eventType=" + type,
                    "Potential port-probe activity requires analyst review."));
        }
        if ("HTTP_FLOOD".equals(type) || "DDOS".equals(type)) {
            detections.add(new RuleDetection(
                    "HTTP_FLOOD",
                    "HIGH",
                    75,
                    "eventType=" + type,
                    "Potential flooding pattern requires analyst review."));
        }
        return detections;
    }
}
