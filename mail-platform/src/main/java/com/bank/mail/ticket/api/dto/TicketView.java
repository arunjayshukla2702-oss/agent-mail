package com.bank.mail.ticket.api.dto;

import java.time.Instant;
import java.util.Map;

/** UI-facing ticket projection (PII already masked) — list and header (§10.3). */
public record TicketView(
        String id,
        String ticketNumber,
        String conversationId,
        String customer,
        String customerEmailMasked,
        String category,
        String subCategory,
        String priority,
        String language,
        String sentiment,
        String status,
        String assignedLevel,
        String operationMode,
        Double confidence,
        int reopenCount,
        Map<String, Object> entities,
        Instant openedAt,
        Instant slaDueAt,
        boolean slaBreached) {
}
