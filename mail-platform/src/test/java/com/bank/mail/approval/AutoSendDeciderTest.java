package com.bank.mail.approval;

import com.bank.mail.approval.mode.AutoSendDecider;
import com.bank.mail.approval.mode.OperationMode;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AutoSendDeciderTest {

    private final AutoSendDecider decider = new AutoSendDecider();
    private final BigDecimal threshold = new BigDecimal("0.90");

    @Test
    void manualAlwaysRequiresHuman() {
        assertThat(decider.decide(OperationMode.MANUAL, 0.99, threshold, false, false))
                .isEqualTo(AutoSendDecider.Decision.HUMAN_REQUIRED);
    }

    @Test
    void semiAutoAutoSendsAboveThreshold() {
        assertThat(decider.decide(OperationMode.SEMI_AUTO, 0.95, threshold, false, false))
                .isEqualTo(AutoSendDecider.Decision.AUTO_SEND);
    }

    @Test
    void semiAutoRequiresHumanBelowThreshold() {
        assertThat(decider.decide(OperationMode.SEMI_AUTO, 0.80, threshold, false, false))
                .isEqualTo(AutoSendDecider.Decision.HUMAN_REQUIRED);
    }

    @Test
    void autoSendsWhenConfident() {
        assertThat(decider.decide(OperationMode.AUTO, 0.97, threshold, false, false))
                .isEqualTo(AutoSendDecider.Decision.AUTO_SEND);
    }

    @Test
    void twoEyeAlwaysWins() {
        assertThat(decider.decide(OperationMode.AUTO, 0.99, threshold, true, false))
                .isEqualTo(AutoSendDecider.Decision.TWO_EYE_REQUIRED);
    }

    @Test
    void safetyNetForcesHumanEvenInAuto() {
        assertThat(decider.decide(OperationMode.AUTO, 0.99, threshold, false, true))
                .isEqualTo(AutoSendDecider.Decision.HUMAN_REQUIRED);
    }
}
