package com.bank.mail.llm.advisors;

import com.bank.mail.pii.detector.PiiDetector;
import com.bank.mail.pii.detector.PiiFinding;
import org.springframework.stereotype.Component;

import java.util.List;

/** Scans the draft for residual PII before it can be shown/sent (§7.6, §16.1). */
@Component
public class PiiLeakAdvisor {

    private final PiiDetector detector;

    public PiiLeakAdvisor(PiiDetector detector) {
        this.detector = detector;
    }

    public AdvisorResult review(String draft) {
        List<PiiFinding> findings = detector.scan(draft);
        if (findings.isEmpty()) {
            return new AdvisorResult("PiiLeakAdvisor", true, 1.0, "no PII detected");
        }
        String types = findings.stream().map(PiiFinding::type).distinct().toList().toString();
        return new AdvisorResult("PiiLeakAdvisor", false, 0.0, "PII leak detected: " + types);
    }
}
