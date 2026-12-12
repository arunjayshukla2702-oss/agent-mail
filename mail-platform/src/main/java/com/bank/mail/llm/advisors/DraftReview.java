package com.bank.mail.llm.advisors;

import java.util.List;

/**
 * Combined verdict of the advisor chain over a candidate draft.
 *
 * @param accept         safe to surface/send (PII-safe AND grounded)
 * @param piiSafe        no PII leak
 * @param groundingScore 0..1
 * @param toneMatch      register matches customer emotion
 * @param confidence     calibrated confidence (§7.6 ConfidenceAdvisor)
 * @param results        per-advisor detail for the generation record / audit
 */
public record DraftReview(
        boolean accept,
        boolean piiSafe,
        double groundingScore,
        boolean toneMatch,
        double confidence,
        List<AdvisorResult> results) {
}
