package com.bank.mail.ticket.api.dto;

import java.time.Instant;

/** UI-facing message projection (§10.5 conversation thread). */
public record MessageView(
        String id,
        String direction,
        String senderType,
        String body,
        boolean aiDraft,
        boolean internalNote,
        Instant sentAt,
        Instant createdAt) {
}
