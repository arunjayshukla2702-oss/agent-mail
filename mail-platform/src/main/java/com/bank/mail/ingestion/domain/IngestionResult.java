package com.bank.mail.ingestion.domain;

import java.util.UUID;

/** Outcome of ingesting one email — what happened and the resulting ticket. */
public record IngestionResult(
        boolean duplicate,
        String action,            // NEW | APPEND | REOPEN | DUPLICATE
        UUID ticketId,
        String ticketNumber,
        String categoryCode,
        String priority,
        String language,
        double confidence,
        UUID draftMessageId,
        boolean draftAccepted,
        String dispatch,          // AUTO_SENT | HUMAN_QUEUE | TWO_EYE_QUEUE
        boolean autoSent) {

    public static IngestionResult duplicateResult() {
        return new IngestionResult(true, "DUPLICATE", null, null, null, null, null, 0, null, false, "NONE", false);
    }
}
