package com.bank.mail.approval;

import com.bank.mail.approval.policy.DisputeRules;
import com.bank.mail.ticket.domain.Ticket;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DisputeRulesTest {

    private final DisputeRules rules = new DisputeRules();

    private Ticket dispute(Object amount) {
        Ticket t = new Ticket();
        t.setCategoryCode("TRANSACTION_DISPUTE");
        t.setEntities(amount == null ? null : Map.of("amount", amount));
        return t;
    }

    @Test
    void aboveThresholdIsHighValue() {
        assertThat(rules.isHighValueDispute(dispute(75000))).isTrue();
        assertThat(rules.isHighValueDispute(dispute("₹1,20,000"))).isTrue();   // symbols/commas stripped
    }

    @Test
    void atOrBelowThresholdIsNot() {
        assertThat(rules.isHighValueDispute(dispute(50000))).isFalse();
        assertThat(rules.isHighValueDispute(dispute(12000))).isFalse();
        assertThat(rules.isHighValueDispute(dispute(null))).isFalse();
    }

    @Test
    void otherCategoriesAreNeverHighValueDispute() {
        Ticket t = new Ticket();
        t.setCategoryCode("CARD_BLOCK");
        t.setEntities(Map.of("amount", 999999));
        assertThat(rules.isHighValueDispute(t)).isFalse();
        assertThat(rules.isHighValueDispute(null)).isFalse();
    }
}
