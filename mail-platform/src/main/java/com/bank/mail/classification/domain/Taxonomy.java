package com.bank.mail.classification.domain;

import java.util.List;
import java.util.Set;

/**
 * The 32-category taxonomy (§3.1) as code constants. Mirrors the {@code category}
 * seed (V4). Used to (a) enumerate valid codes inside the classification prompt so
 * a real LLM cannot invent labels, and (b) validate/repair the LLM's answer.
 */
public final class Taxonomy {

    private Taxonomy() { }

    public static final List<String> CODES = List.of(
            "CARD_BLOCK", "CARD_ACTIVATION", "PIN_ISSUES", "CREDIT_LIMIT",
            "TRANSACTION_DISPUTE", "FRAUD_REPORTING", "STATEMENT_REQUEST", "REWARD_POINTS",
            "EMI_INSTALLMENTS", "BALANCE_TRANSFER", "ADD_ON_CARD", "INTERNATIONAL_USAGE",
            "CONTACTLESS_NFC", "CHARGES_FEES", "CARD_REPLACEMENT", "ADDRESS_CONTACT_UPDATE",
            "KYC_DOCUMENTATION", "AUTOPAY_BILL_PAYMENT", "CASH_ADVANCE_ATM", "INSURANCE_ON_CARD",
            "LOAN_ON_CARD", "CARD_CLOSURE", "CVV_CARD_DETAILS", "ONLINE_TXN_DECLINE",
            "MERCHANT_DISPUTE", "REFUND_STATUS", "WELCOME_KIT_DISPATCH", "REWARD_CATALOGUE",
            "GENERAL_ENQUIRY", "COMPLAINT_ESCALATION", "PRAISE_APPRECIATION", "OTHER_UNCLASSIFIED");

    private static final Set<String> CODE_SET = Set.copyOf(CODES);

    public static boolean isValid(String code) {
        return code != null && CODE_SET.contains(code);
    }

    /**
     * Repair a near-miss label from the LLM (e.g. "REWARDS" → REWARD_POINTS,
     * "DISPUTE" → TRANSACTION_DISPUTE). Falls back to OTHER_UNCLASSIFIED.
     */
    public static String normalise(String raw) {
        if (raw == null || raw.isBlank()) {
            return "OTHER_UNCLASSIFIED";
        }
        String candidate = raw.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        if (CODE_SET.contains(candidate)) {
            return candidate;
        }
        // Token match with plural tolerance: any candidate token matching any code
        // token picks the first (most canonical) code in taxonomy order.
        String[] candidateTokens = candidate.split("_");
        for (String code : CODES) {
            for (String codeToken : code.split("_")) {
                for (String token : candidateTokens) {
                    if (tokenMatch(codeToken, token)) {
                        return code;
                    }
                }
            }
        }
        return "OTHER_UNCLASSIFIED";
    }

    private static boolean tokenMatch(String a, String b) {
        if (a.length() < 4 || b.length() < 4) {
            return a.equals(b) && a.length() >= 4;   // ignore short/noise tokens (ON, ATM…)
        }
        return a.equals(b) || singular(a).equals(singular(b));
    }

    private static String singular(String s) {
        return s.endsWith("S") ? s.substring(0, s.length() - 1) : s;
    }
}
