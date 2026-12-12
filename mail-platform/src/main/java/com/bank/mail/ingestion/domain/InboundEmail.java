package com.bank.mail.ingestion.domain;

import java.time.Instant;

/**
 * A raw inbound email as received from Microsoft Graph (§5.2) or injected via the
 * simulate endpoint. Carries unmasked content — PII masking happens at ingestion,
 * before anything is persisted, logged or sent to the LLM (§16.1).
 */
public record InboundEmail(
        String from,
        String fromName,
        String subject,
        String body,
        String conversationId,
        String internetMessageId,
        Instant receivedAt) {

    public String idempotencyBasis() {
        return (internetMessageId == null ? "" : internetMessageId) + "|"
                + (receivedAt == null ? "" : receivedAt.toString());
    }
}
