package com.bank.mail.ticket.service;

import com.bank.mail.approval.mode.OperationMode;
import com.bank.mail.approval.mode.OperationModeService;
import com.bank.mail.approval.policy.ApprovalPolicyService;
import com.bank.mail.classification.domain.ClassificationResult;
import com.bank.mail.shared.exception.NotFoundException;
import com.bank.mail.shared.util.Hashing;
import com.bank.mail.ticket.domain.Direction;
import com.bank.mail.ticket.domain.Level;
import com.bank.mail.ticket.domain.SenderType;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketMessage;
import com.bank.mail.ticket.domain.TicketStatus;
import com.bank.mail.ticket.repository.TicketMessageRepository;
import com.bank.mail.ticket.repository.TicketRepository;
import com.bank.mail.ticket.statemachine.TicketStateMachine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Ticket lifecycle persistence, transitions, threading and reopen (§6). */
@Service
public class TicketService {

    private final TicketRepository ticketRepo;
    private final TicketMessageRepository messageRepo;
    private final TicketStateMachine stateMachine;
    private final TicketNumberGenerator numberGenerator;
    private final ReopenEvaluator reopenEvaluator;
    private final ApprovalPolicyService policyService;
    private final OperationModeService modeService;
    private final com.bank.mail.shared.security.CryptoService crypto;

    public TicketService(TicketRepository ticketRepo, TicketMessageRepository messageRepo,
                         TicketStateMachine stateMachine, TicketNumberGenerator numberGenerator,
                         ReopenEvaluator reopenEvaluator, ApprovalPolicyService policyService,
                         OperationModeService modeService, com.bank.mail.shared.security.CryptoService crypto) {
        this.ticketRepo = ticketRepo;
        this.messageRepo = messageRepo;
        this.stateMachine = stateMachine;
        this.numberGenerator = numberGenerator;
        this.reopenEvaluator = reopenEvaluator;
        this.policyService = policyService;
        this.modeService = modeService;
        this.crypto = crypto;
    }

    @Transactional(readOnly = true)
    public Ticket require(UUID id) {
        return ticketRepo.findById(id).orElseThrow(() -> new NotFoundException("Ticket not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<Ticket> list(TicketStatus status) {
        return status == null
                ? ticketRepo.findTop200ByOrderByOpenedAtDesc()
                : ticketRepo.findTop200ByStatusOrderByOpenedAtDesc(status);
    }

    @Transactional(readOnly = true)
    public List<TicketMessage> messages(UUID ticketId) {
        return messageRepo.findByTicketIdOrderByCreatedAtAsc(ticketId);
    }

    @Transactional(readOnly = true)
    public Optional<Ticket> latestThreadMatch(String customerEmail, String conversationId) {
        if (conversationId == null) {
            return Optional.empty();
        }
        List<Ticket> matches = ticketRepo
                .findByCustomerEmailIdxAndConversationIdOrderByOpenedAtDesc(crypto.blindIndex(customerEmail), conversationId);
        return matches.isEmpty() ? Optional.empty() : Optional.of(matches.get(0));
    }

    public ReopenEvaluator.Decision reopenDecision(Ticket match) {
        if (match == null) {
            return ReopenEvaluator.Decision.NEW;
        }
        int window = policyService.reopenWindowDays(match.getCategoryCode());
        Instant closedAt = match.getClosedAt() != null ? match.getClosedAt() : match.getResolvedAt();
        return reopenEvaluator.decide(match.getStatus(), closedAt, window, Instant.now());
    }

    /** Create the initial ticket shell for a new inbound email (status NEW). */
    @Transactional
    public Ticket createInbound(String customerEmail, String customerNameMasked,
                                String conversationId, String internetMessageId) {
        Ticket ticket = new Ticket();
        ticket.setTicketNumber(numberGenerator.next());
        ticket.setCustomerEmail(customerEmail);                    // encrypted at rest by the converter
        ticket.setCustomerEmailIdx(crypto.blindIndex(customerEmail));
        ticket.setCustomerNameMasked(customerNameMasked);
        ticket.setConversationId(conversationId);
        ticket.setInternetMessageId(internetMessageId);
        ticket.setStatus(TicketStatus.NEW);
        ticket.setAssignedLevel(Level.MONITORING);
        ticket.setOpenedAt(Instant.now());
        ticket.setLastMessageAt(Instant.now());
        return ticketRepo.save(ticket);
    }

    /** Apply classification output and move the ticket into IN_PROGRESS with SLA + mode (§20.1 step 8). */
    @Transactional
    public Ticket applyClassification(Ticket ticket, ClassificationResult cls) {
        ticket.setCategoryCode(cls.categoryCode());
        ticket.setSubCategoryCode(cls.subCategoryCode());
        ticket.setPriority(cls.priority());
        ticket.setLanguage(cls.language());
        ticket.setSentiment(cls.sentiment());
        ticket.setConfidence(BigDecimal.valueOf(cls.confidence()));
        ticket.setEntities(cls.entities());

        Level minLevel = policyService.minApproverLevel(cls.categoryCode());
        ticket.setAssignedLevel(minLevel);
        OperationMode mode = modeService.effectiveMode(cls.categoryCode());
        ticket.setOperationMode(mode);

        int slaHours = policyService.slaHours(cls.categoryCode());
        ticket.setSlaDueAt(Instant.now().plus(slaHours, ChronoUnit.HOURS));

        transition(ticket, TicketStatus.IN_PROGRESS);
        return ticketRepo.save(ticket);
    }

    @Transactional
    public TicketMessage recordMessage(Ticket ticket, Direction direction, SenderType senderType,
                                       UUID senderId, String bodyRedacted, boolean aiDraft, boolean internalNote) {
        TicketMessage message = new TicketMessage();
        message.setTicketId(ticket.getId());
        message.setDirection(direction);
        message.setSenderType(senderType);
        message.setSenderId(senderId);
        message.setBodyRedacted(bodyRedacted);
        message.setBodyHash(Hashing.sha256(bodyRedacted));
        message.setAiDraft(aiDraft);
        message.setInternalNote(internalNote);
        if (direction == Direction.OUTBOUND && !aiDraft) {
            message.setSentAt(Instant.now());
        }
        TicketMessage saved = messageRepo.save(message);
        ticket.setLastMessageAt(Instant.now());
        ticketRepo.save(ticket);
        return saved;
    }

    /** Reopen a closed/resolved ticket on a new customer reply within the window (§6.1). */
    @Transactional
    public Ticket reopen(Ticket ticket) {
        transition(ticket, TicketStatus.REOPENED);
        ticket.setReopenCount(ticket.getReopenCount() + 1);
        ticket.setReopenedAt(Instant.now());
        ticket.setAssignedLevel(Level.MONITORING);          // reopen defaults to Monitoring (§6.1)
        ticketRepo.save(ticket);
        transition(ticket, TicketStatus.IN_PROGRESS);
        return ticketRepo.save(ticket);
    }

    /** Guarded status transition (§6.2). */
    @Transactional
    public Ticket transition(Ticket ticket, TicketStatus to) {
        stateMachine.assertTransition(ticket.getStatus(), to);
        ticket.setStatus(to);
        if (to == TicketStatus.RESOLVED) {
            ticket.setResolvedAt(Instant.now());
        } else if (to == TicketStatus.CLOSED) {
            ticket.setClosedAt(Instant.now());
        }
        return ticket;
    }

    @Transactional
    public Ticket save(Ticket ticket) {
        return ticketRepo.save(ticket);
    }
}
