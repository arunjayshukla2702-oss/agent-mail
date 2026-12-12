package com.bank.mail.approval.policy;

import com.bank.mail.ticket.domain.Ticket;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Amount-based routing for transaction disputes (§12): a dispute over ₹50,000 is
 * "Manual (always)" with 2-eye and Tech authority, regardless of the category's
 * mode ceiling. Enforced in code (not just the policy table) so a config change or
 * bug cannot auto-send a large dispute.
 */
@Component
public class DisputeRules {

    public static final BigDecimal HIGH_VALUE_THRESHOLD = new BigDecimal("50000");
    private static final String DISPUTE = "TRANSACTION_DISPUTE";

    public boolean isHighValueDispute(Ticket ticket) {
        if (ticket == null || !DISPUTE.equals(ticket.getCategoryCode())) {
            return false;
        }
        return amount(ticket.getEntities()).compareTo(HIGH_VALUE_THRESHOLD) > 0;
    }

    private BigDecimal amount(Map<String, Object> entities) {
        if (entities == null) {
            return BigDecimal.ZERO;
        }
        Object raw = entities.get("amount");
        if (raw == null) {
            return BigDecimal.ZERO;
        }
        try {
            // Strip currency symbols / commas the LLM may include.
            String cleaned = raw.toString().replaceAll("[^0-9.]", "");
            return cleaned.isEmpty() ? BigDecimal.ZERO : new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}
