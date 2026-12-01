package com.cybnexis.service.event;

import java.util.List;

public interface DetectionRule {
    List<RuleDetection> evaluate(CentralEvent event);
}
