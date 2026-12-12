package com.bank.mail.llm.gateway;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministic keyword classifier that backs {@link StubLlmGateway} so the whole
 * pipeline runs end-to-end with no LLM credentials. It is intentionally simple —
 * the real classification comes from Claude in the {@code claude} profile — but it
 * produces plausible, stable results across all 32 categories (§3).
 */
final class KeywordClassifier {

    record Result(String category, String priority, String sentiment, double confidence,
                  String suggestedAction, String reasoning) { }

    // Ordered most-specific → least-specific so earlier high-signal categories win ties.
    private static final Map<String, List<String>> KEYWORDS = new LinkedHashMap<>();
    private static final Map<String, String> PRIORITY = new LinkedHashMap<>();
    private static final Map<String, String> ACTION = new LinkedHashMap<>();

    static {
        put("FRAUD_REPORTING", "CRITICAL", "ESCALATE_TO_FRAUD_TEAM",
                "fraud", "phishing", "skimming", "unauthorized", "unauthorised", "identity theft", "scam", "hacked");
        put("COMPLAINT_ESCALATION", "CRITICAL", "ESCALATE_TO_GRIEVANCE",
                "complaint", "escalate", "legal notice", "grievance", "ombudsman", "unacceptable", "worst");
        put("CARD_BLOCK", "HIGH", "BLOCK_CARD_AND_ISSUE_REPLACEMENT",
                "stolen", "lost", "block my", "block the", "blocked", "misplaced");
        put("MERCHANT_DISPUTE", "HIGH", "RAISE_MERCHANT_DISPUTE",
                "merchant", "service not rendered", "not delivered goods", "refund pending from");
        put("TRANSACTION_DISPUTE", "HIGH", "RAISE_DISPUTE",
                "dispute", "unrecognized", "unrecognised", "duplicate charge", "wrong amount", "double charged");
        put("PIN_ISSUES", "MEDIUM", "ASSIST_PIN_RESET", "pin reset", "forgot pin", "pin not received", "pin locked", " pin");
        put("CREDIT_LIMIT", "MEDIUM", "REVIEW_LIMIT", "credit limit", "limit increase", "limit enhancement", "available limit");
        put("CARD_ACTIVATION", "MEDIUM", "ASSIST_ACTIVATION", "activate", "activation");
        put("EMI_INSTALLMENTS", "MEDIUM", "ASSIST_EMI", "emi", "installment", "instalment", "foreclosure");
        put("BALANCE_TRANSFER", "MEDIUM", "ASSIST_BALANCE_TRANSFER", "balance transfer");
        put("ADD_ON_CARD", "MEDIUM", "ASSIST_ADDON", "add-on", "addon", "add on card", "supplementary card");
        put("INTERNATIONAL_USAGE", "MEDIUM", "TOGGLE_INTERNATIONAL", "international", "abroad", "foreign currency", "overseas");
        put("CONTACTLESS_NFC", "LOW", "TOGGLE_CONTACTLESS", "contactless", "tap to pay", "tap-to-pay", "nfc");
        put("CARD_REPLACEMENT", "MEDIUM", "ISSUE_REPLACEMENT", "replacement", "replace my card", "damaged card", "expired card");
        put("ADDRESS_CONTACT_UPDATE", "LOW", "UPDATE_CONTACT", "change address", "update address", "update mobile", "update email");
        put("KYC_DOCUMENTATION", "MEDIUM", "ASSIST_KYC", "kyc", "re-kyc", "update pan", "update aadhaar", "income proof");
        put("AUTOPAY_BILL_PAYMENT", "MEDIUM", "ASSIST_AUTOPAY", "autopay", "auto-pay", "auto debit", "bill payment", "standing instruction");
        put("CASH_ADVANCE_ATM", "MEDIUM", "ASSIST_CASH_ADVANCE", "cash advance", "atm withdrawal", "atm decline", "cash limit");
        put("INSURANCE_ON_CARD", "MEDIUM", "ASSIST_INSURANCE", "insurance", "purchase protection", "travel cover", "claim status");
        put("LOAN_ON_CARD", "MEDIUM", "ASSIST_LOAN", "loan on card", "loan against card", "instant loan");
        put("CARD_CLOSURE", "MEDIUM", "PROCESS_CLOSURE", "close my card", "card closure", "cancel my card", "close the card");
        put("CVV_CARD_DETAILS", "LOW", "ASSIST_CARD_DETAILS", "cvv not", "virtual card", "card details");
        put("ONLINE_TXN_DECLINE", "MEDIUM", "TROUBLESHOOT_DECLINE", "declined", "3ds", "otp not received", "tokenization", "transaction failed");
        put("REFUND_STATUS", "MEDIUM", "CHECK_REFUND", "refund", "refund not credited", "refund pending");
        put("CHARGES_FEES", "LOW", "EXPLAIN_CHARGES", "annual fee", "late fee", "late payment fee", "gst", "markup", "charge for");
        put("STATEMENT_REQUEST", "LOW", "SEND_STATEMENT", "statement", "e-statement", "bill copy");
        put("REWARD_POINTS", "LOW", "ASSIST_REWARDS", "reward points", "points balance", "points not credited", "redeem points");
        put("REWARD_CATALOGUE", "LOW", "ASSIST_CATALOGUE", "catalogue", "catalog", "voucher not received");
        put("WELCOME_KIT_DISPATCH", "LOW", "TRACK_DISPATCH", "welcome kit", "kit not delivered", "card not received");
        put("PRAISE_APPRECIATION", "LOW", "ACKNOWLEDGE_PRAISE", "thank you", "thanks", "appreciate", "excellent service", "great service");
        put("GENERAL_ENQUIRY", "LOW", "ANSWER_ENQUIRY", "enquiry", "inquiry", "information", "eligibility", "how do i");
    }

    private static void put(String cat, String priority, String action, String... kws) {
        KEYWORDS.put(cat, List.of(kws));
        PRIORITY.put(cat, priority);
        ACTION.put(cat, action);
    }

    Result classify(String text) {
        String lower = text == null ? "" : text.toLowerCase();
        String best = null;
        int bestHits = 0;
        for (Map.Entry<String, List<String>> e : KEYWORDS.entrySet()) {
            int hits = 0;
            for (String kw : e.getValue()) {
                if (lower.contains(kw)) {
                    hits++;
                }
            }
            if (hits > bestHits) {
                bestHits = hits;
                best = e.getKey();
            }
        }
        if (best == null) {
            return new Result("OTHER_UNCLASSIFIED", "LOW", detectSentiment(lower), 0.45,
                    "FLAG_FOR_REVIEW", "No category keywords matched; flagged for human review.");
        }
        double confidence = Math.min(0.97, 0.74 + 0.08 * bestHits);
        return new Result(best, PRIORITY.get(best), detectSentiment(lower), confidence,
                ACTION.get(best), "Matched " + bestHits + " keyword signal(s) for " + best + ".");
    }

    private String detectSentiment(String lower) {
        if (containsAny(lower, "fraud", "stolen", "scam", "hacked", "panic", "urgent", "immediately")) {
            return "distressed";
        }
        if (containsAny(lower, "angry", "worst", "unacceptable", "escalate", "furious", "terrible")) {
            return "angry";
        }
        if (containsAny(lower, "thank", "appreciate", "great", "excellent", "happy")) {
            return "positive";
        }
        return "neutral";
    }

    private boolean containsAny(String text, String... needles) {
        for (String n : needles) {
            if (text.contains(n)) {
                return true;
            }
        }
        return false;
    }
}
