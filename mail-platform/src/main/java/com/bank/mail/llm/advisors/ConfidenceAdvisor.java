package com.bank.mail.llm.advisors;

import org.springframework.stereotype.Component;

/**
 * Produces a calibrated confidence by blending the classification confidence with
 * grounding and tone signals (§7.6 ConfidenceAdvisor). Drives the low-confidence
 * banner (§10.8) and the auto-send threshold in Semi-Auto/Auto modes (§11A).
 */
@Component
public class ConfidenceAdvisor {

    public double calibrate(double classificationConfidence, double groundingScore, boolean toneMatch) {
        double tone = toneMatch ? 1.0 : 0.6;
        // Weighted blend; grounding is weighted highest because an ungrounded reply
        // is the most dangerous failure mode (§15.2 invariant #2).
        double blended = 0.4 * classificationConfidence + 0.45 * groundingScore + 0.15 * tone;
        return Math.round(Math.min(1.0, Math.max(0.0, blended)) * 1000.0) / 1000.0;
    }
}
