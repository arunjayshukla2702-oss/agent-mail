package com.bank.mail.ticket.domain;

/** Ticket lifecycle states (§6.2). PENDING_* are transient workflow states. */
public enum TicketStatus {
    NEW,
    OPEN,
    IN_PROGRESS,
    ESCALATED,
    PENDING_SECOND_APPROVAL,
    PENDING_SEND,
    RESOLVED,
    CLOSED,
    REOPENED
}
