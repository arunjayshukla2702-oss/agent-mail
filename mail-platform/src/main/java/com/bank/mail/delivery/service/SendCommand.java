package com.bank.mail.delivery.service;

import java.util.UUID;

/** Everything needed to send one approved reply after the undo window. */
public record SendCommand(
        UUID ticketId,
        String to,
        String subject,
        String body,
        String conversationId,
        UUID decisionBy) {
}
