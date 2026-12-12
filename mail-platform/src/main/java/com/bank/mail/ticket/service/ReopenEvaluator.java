package com.bank.mail.ticket.service;

import com.bank.mail.ticket.domain.TicketStatus;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Decides what to do with an inbound email that matches an existing thread (§6.1):
 * REOPEN a recently-closed ticket within its per-category window, APPEND to a live
 * ticket, or create a NEW ticket if the window has passed.
 */
@Component
public class ReopenEvaluator {

    public enum Decision { NEW, APPEND, REOPEN }

    /**
     * @param matchedStatus status of the matched ticket, or null if no match
     * @param closedOrResolvedAt when the matched ticket was closed/resolved (may be null)
     * @param windowDays per-category reopen window (§12)
     * @param now current time
     */
    public Decision decide(TicketStatus matchedStatus, Instant closedOrResolvedAt, int windowDays, Instant now) {
        if (matchedStatus == null) {
            return Decision.NEW;
        }
        if (matchedStatus == TicketStatus.CLOSED || matchedStatus == TicketStatus.RESOLVED) {
            if (closedOrResolvedAt == null) {
                return Decision.REOPEN;
            }
            long days = Duration.between(closedOrResolvedAt, now).toDays();
            return days <= windowDays ? Decision.REOPEN : Decision.NEW;
        }
        // Any live (open/in-progress/escalated/...) ticket → append to the thread.
        return Decision.APPEND;
    }
}
