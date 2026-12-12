package com.bank.mail.approval.mode;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Decides whether the AI may auto-send or a human must approve (§11A.1). Encodes
 * the Manual / Semi-Auto / Auto rules plus the invariant safety nets (§11A.7) that
 * always force a human back into the loop.
 */
@Component
public class AutoSendDecider {

    public enum Decision { AUTO_SEND, HUMAN_REQUIRED, TWO_EYE_REQUIRED }

    /**
     * @param mode              effective operation mode for the category
     * @param confidence        calibrated draft confidence
     * @param threshold         auto-send confidence threshold (default 0.90)
     * @param requiresTwoEye    policy requires a second approver
     * @param safetyNetTriggered any §11A.7 trigger (API down, legal keywords, etc.)
     */
    public Decision decide(OperationMode mode, double confidence, BigDecimal threshold,
                           boolean requiresTwoEye, boolean safetyNetTriggered) {
        if (requiresTwoEye) {
            return Decision.TWO_EYE_REQUIRED;
        }
        if (safetyNetTriggered || mode == null || mode == OperationMode.MANUAL) {
            return Decision.HUMAN_REQUIRED;
        }
        double t = threshold == null ? 0.90 : threshold.doubleValue();
        return switch (mode) {
            case AUTO -> confidence >= t ? Decision.AUTO_SEND : Decision.HUMAN_REQUIRED;
            case SEMI_AUTO -> confidence >= t ? Decision.AUTO_SEND : Decision.HUMAN_REQUIRED;
            default -> Decision.HUMAN_REQUIRED;
        };
    }
}
