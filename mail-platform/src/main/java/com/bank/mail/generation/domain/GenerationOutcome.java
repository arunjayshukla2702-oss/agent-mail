package com.bank.mail.generation.domain;

import java.util.UUID;

/**
 * Result of producing an AI draft.
 *
 * @param messageId    the persisted AI-draft ticket_message id (is_ai_draft=true)
 * @param generationId the generation_record id (audit/training linkage)
 * @param draftText    the draft body (PII-safe)
 * @param accepted     advisors accepted it (PII-safe AND grounded)
 * @param confidence   calibrated confidence (§7.6)
 * @param piiSafe      no PII leak
 * @param groundingScore 0..1
 * @param toneMatch    register matches customer emotion
 */
public record GenerationOutcome(
        UUID messageId,
        UUID generationId,
        String draftText,
        boolean accepted,
        double confidence,
        boolean piiSafe,
        double groundingScore,
        boolean toneMatch) {
}
