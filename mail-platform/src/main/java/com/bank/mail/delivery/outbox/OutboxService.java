package com.bank.mail.delivery.outbox;

import com.bank.mail.delivery.client.MailSender;
import com.bank.mail.ticket.domain.Direction;
import com.bank.mail.ticket.domain.SenderType;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketStatus;
import com.bank.mail.ticket.repository.TicketMessageRepository;
import com.bank.mail.ticket.service.TicketService;
import com.bank.mail.tracker.service.AuditService;
import com.bank.mail.web.realtime.RealtimeBroadcaster;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Owns the outbound-message outbox (§B fix). {@code enqueue*} runs inside the
 * caller's transaction (the send becomes durable with the state change); the relay
 * calls {@link #claim}/{@link #markSent}/{@link #markFailed} around a send that
 * happens OUTSIDE any transaction, so no customer email is ever sent inside a
 * business transaction.
 */
@Service
public class OutboxService {

    private static final Logger log = LoggerFactory.getLogger(OutboxService.class);
    private static final int MAX_ATTEMPTS = 6;

    private final OutboundMessageRepository repo;
    private final MailSender mailSender;
    private final TicketService ticketService;
    private final TicketMessageRepository messageRepo;
    private final AuditService auditService;
    private final RealtimeBroadcaster broadcaster;

    public OutboxService(OutboundMessageRepository repo, MailSender mailSender, TicketService ticketService,
                         TicketMessageRepository messageRepo, AuditService auditService,
                         RealtimeBroadcaster broadcaster) {
        this.repo = repo;
        this.mailSender = mailSender;
        this.ticketService = ticketService;
        this.messageRepo = messageRepo;
        this.auditService = auditService;
        this.broadcaster = broadcaster;
    }

    private String subject(Ticket ticket) {
        return "Re: your credit-card query [" + ticket.getTicketNumber() + "]";
    }

    /** Enqueue an immediate auto-acknowledgement (does not resolve the ticket). */
    public OutboundMessage enqueueAutoAck(Ticket ticket, String body) {
        return enqueue(ticket, body, "AUTO_ACK", SenderType.SYSTEM, null, null, false, null, Instant.now());
    }

    /** Enqueue an autonomous reply (Semi-Auto/Auto) — resolves the ticket on send. */
    public OutboundMessage enqueueAutoSend(Ticket ticket, UUID draftMessageId, String body, UUID decisionBy) {
        return enqueue(ticket, body, "AUTO_SEND", SenderType.AI, decisionBy, draftMessageId, true, null, Instant.now());
    }

    /** Enqueue an approved reply held for the undo window; returns the undo token. */
    public String enqueueApprovedReply(Ticket ticket, String body, UUID decisionBy, String kind,
                                       int undoWindowSeconds) {
        String undoToken = UUID.randomUUID().toString();
        enqueue(ticket, body, kind, SenderType.HUMAN, decisionBy, null, true, undoToken,
                Instant.now().plusSeconds(undoWindowSeconds));
        return undoToken;
    }

    @Transactional
    public OutboundMessage enqueue(Ticket ticket, String body, String kind, SenderType senderType,
                                   UUID decisionBy, UUID draftMessageId, boolean resolveOnSend,
                                   String undoToken, Instant sendAfter) {
        OutboundMessage m = new OutboundMessage();
        m.setTicketId(ticket.getId());
        m.setOutboundKey(UUID.randomUUID().toString());   // §15.4 per-send idempotency key
        m.setRecipient(ticket.getCustomerEmail());
        m.setSubject(subject(ticket));
        m.setBody(body);
        m.setConversationId(ticket.getConversationId());
        m.setKind(kind);
        m.setSenderType(senderType.name());
        m.setDecisionBy(decisionBy);
        m.setDraftMessageId(draftMessageId);
        m.setResolveOnSend(resolveOnSend);
        m.setUndoToken(undoToken);
        m.setSendAfter(sendAfter);
        return repo.save(m);
    }

    /** Durable undo (§11.4): cancel the pending send. @return true if it was still cancellable. */
    @Transactional
    public boolean cancel(String undoToken) {
        return repo.cancelByUndoToken(undoToken) > 0;
    }

    // --- relay-facing operations --------------------------------------------

    @Transactional(readOnly = true)
    public List<UUID> findDueIds(int batch) {
        return repo.findDue(Instant.now(), PageRequest.of(0, batch)).stream()
                .map(OutboundMessage::getId).toList();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean claim(UUID id) {
        return repo.claim(id) > 0;
    }

    /** Called by the relay AFTER a successful send (send happened outside any tx). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markSent(UUID id, String providerMessageId) {
        OutboundMessage m = repo.findById(id).orElseThrow();
        m.setStatus(OutboundMessage.Status.SENT.name());
        m.setProviderMessageId(providerMessageId);
        m.setSentAt(Instant.now());
        repo.save(m);

        Ticket ticket = ticketService.require(m.getTicketId());
        if (m.getDraftMessageId() != null) {
            messageRepo.findById(m.getDraftMessageId()).ifPresent(msg -> {
                msg.setAiDraft(false);
                msg.setSentAt(Instant.now());
                messageRepo.save(msg);
            });
        } else {
            ticketService.recordMessage(ticket, Direction.OUTBOUND, SenderType.valueOf(m.getSenderType()),
                    m.getDecisionBy(), m.getBody(), false, false);
        }
        if (m.isResolveOnSend() && ticket.getStatus() != TicketStatus.RESOLVED
                && ticket.getStatus() != TicketStatus.CLOSED) {
            ticketService.transition(ticket, TicketStatus.RESOLVED);
            ticketService.save(ticket);
        }
        auditService.record(m.getDecisionBy(), senderActor(m.getSenderType()),
                "AUTO_ACK".equals(m.getKind()) ? "AUTO_ACK_SENT" : "REPLY_SENT",
                "ticket", ticket.getId().toString(),
                Map.of("ticketNumber", ticket.getTicketNumber(), "kind", m.getKind(),
                        "outboundKey", m.getOutboundKey()));
        broadcaster.broadcast("inbox", "ticket.status_changed",
                Map.of("ticketId", ticket.getId().toString(), "status", ticket.getStatus().name()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markFailed(UUID id, String error) {
        OutboundMessage m = repo.findById(id).orElseThrow();
        m.setLastError(error);
        // Retry until the cap, then park as FAILED for ops (no silent drop).
        m.setStatus(m.getAttempts() >= MAX_ATTEMPTS
                ? OutboundMessage.Status.FAILED.name() : OutboundMessage.Status.PENDING.name());
        m.setSendAfter(Instant.now().plusSeconds(30L * Math.max(1, m.getAttempts())));
        repo.save(m);
        if (OutboundMessage.Status.FAILED.name().equals(m.getStatus())) {
            log.error("Outbound {} parked FAILED after {} attempts: {}", id, m.getAttempts(), error);
        }
    }

    /** Recover rows left in SENDING by a crash mid-dispatch. */
    @Transactional
    public int recoverStuck() {
        List<OutboundMessage> stuck = repo.findAll().stream()
                .filter(m -> OutboundMessage.Status.SENDING.name().equals(m.getStatus())
                        && m.getSendAfter().isBefore(Instant.now().minusSeconds(120)))
                .toList();
        stuck.forEach(m -> { m.setStatus(OutboundMessage.Status.PENDING.name()); repo.save(m); });
        return stuck.size();
    }

    public MailSender mailSender() {
        return mailSender;
    }

    @Transactional(readOnly = true)
    public OutboundMessage load(UUID id) {
        return repo.findById(id).orElseThrow();
    }

    private String senderActor(String senderType) {
        return "HUMAN".equals(senderType) ? "user" : ("AI".equals(senderType) ? "ai" : "system");
    }
}
