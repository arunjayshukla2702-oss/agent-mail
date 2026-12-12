package com.bank.mail.delivery.service;

import com.bank.mail.delivery.outbox.OutboxService;
import com.bank.mail.shared.config.AppProperties;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketStatus;
import com.bank.mail.ticket.service.TicketService;
import com.bank.mail.tracker.service.AuditService;
import com.bank.mail.web.realtime.RealtimeBroadcaster;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * Delivery facade over the transactional outbox (§B fix). Nothing here calls the
 * mail provider directly — every send is enqueued (durably, in the caller's
 * transaction) and dispatched out-of-band by {@code OutboxRelay}. Undo cancels the
 * queued row before its window elapses.
 */
@Service
public class DeliveryService {

    private final OutboxService outbox;
    private final TicketService ticketService;
    private final AuditService auditService;
    private final RealtimeBroadcaster broadcaster;
    private final AppProperties props;

    public DeliveryService(OutboxService outbox, TicketService ticketService, AuditService auditService,
                           RealtimeBroadcaster broadcaster, AppProperties props) {
        this.outbox = outbox;
        this.ticketService = ticketService;
        this.auditService = auditService;
        this.broadcaster = broadcaster;
        this.props = props;
    }

    /** Auto-acknowledgement — enqueued immediate, does not resolve the ticket (§20.1 #9). */
    public void sendAutoAck(Ticket ticket, String body) {
        outbox.enqueueAutoAck(ticket, body);
    }

    /** Autonomous reply (Semi-Auto/Auto) — enqueued immediate; relay resolves on send (§11A). */
    public void autoSend(Ticket ticket, UUID draftMessageId, String body, UUID decisionBy) {
        outbox.enqueueAutoSend(ticket, draftMessageId, body, decisionBy);
    }

    /**
     * Enqueue an approved reply held for the undo window and move the ticket to
     * PENDING_SEND. Returns the undo token (durably cancellable).
     */
    public String scheduleApprovedSend(SendCommand cmd) {
        Ticket ticket = ticketService.require(cmd.ticketId());
        return outbox.enqueueApprovedReply(ticket, cmd.body(), cmd.decisionBy(), "APPROVED_REPLY",
                props.getDelivery().getUndoWindowSeconds());
    }

    /** Cancel a queued send within its window and revert the ticket to IN_PROGRESS (§11.4). */
    @Transactional
    public boolean undo(UUID ticketId, String undoToken) {
        boolean cancelled = outbox.cancel(undoToken);
        if (cancelled) {
            Ticket ticket = ticketService.require(ticketId);
            if (ticket.getStatus() == TicketStatus.PENDING_SEND) {
                ticketService.transition(ticket, TicketStatus.IN_PROGRESS);
                ticketService.save(ticket);
            }
            auditService.record(null, "user", "SEND_UNDONE", "ticket", ticketId.toString(),
                    Map.of("undoToken", undoToken));
            broadcaster.broadcast("inbox", "ticket.status_changed",
                    Map.of("ticketId", ticketId.toString(), "status", "IN_PROGRESS"));
        }
        return cancelled;
    }
}
