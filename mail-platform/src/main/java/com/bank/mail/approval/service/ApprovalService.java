package com.bank.mail.approval.service;

import com.bank.mail.approval.policy.ApprovalPolicy;
import com.bank.mail.approval.policy.ApprovalPolicyService;
import com.bank.mail.delivery.service.DeliveryService;
import com.bank.mail.delivery.service.SendCommand;
import com.bank.mail.feedback.service.FeedbackService;
import com.bank.mail.shared.exception.BusinessException;
import com.bank.mail.shared.security.CurrentUserService;
import com.bank.mail.ticket.domain.Level;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketMessage;
import com.bank.mail.ticket.domain.TicketStatus;
import com.bank.mail.ticket.repository.TicketMessageRepository;
import com.bank.mail.ticket.service.TicketService;
import com.bank.mail.tracker.domain.ApprovalRecord;
import com.bank.mail.tracker.domain.GenerationRecord;
import com.bank.mail.tracker.repository.ApprovalRecordRepository;
import com.bank.mail.tracker.repository.GenerationRecordRepository;
import com.bank.mail.tracker.service.AuditService;
import com.bank.mail.web.realtime.RealtimeBroadcaster;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The human approval workflow (§11): Approve & Send, Manual reply, Escalate,
 * 2-eye co-sign/reject, and Undo. Each decision is written to {@code approval_record}
 * and the WORM audit log; agent edits feed the self-learning loop (§14).
 */
@Service
public class ApprovalService {

    private final TicketService ticketService;
    private final TicketMessageRepository messageRepo;
    private final ApprovalPolicyService policyService;
    private final DeliveryService deliveryService;
    private final FeedbackService feedbackService;
    private final ApprovalRecordRepository approvalRepo;
    private final GenerationRecordRepository generationRepo;
    private final AuditService auditService;
    private final RealtimeBroadcaster broadcaster;
    private final CurrentUserService currentUser;
    private final com.bank.mail.approval.policy.DisputeRules disputeRules;

    public ApprovalService(TicketService ticketService, TicketMessageRepository messageRepo,
                           ApprovalPolicyService policyService, DeliveryService deliveryService,
                           FeedbackService feedbackService, ApprovalRecordRepository approvalRepo,
                           GenerationRecordRepository generationRepo, AuditService auditService,
                           RealtimeBroadcaster broadcaster, CurrentUserService currentUser,
                           com.bank.mail.approval.policy.DisputeRules disputeRules) {
        this.ticketService = ticketService;
        this.messageRepo = messageRepo;
        this.policyService = policyService;
        this.deliveryService = deliveryService;
        this.feedbackService = feedbackService;
        this.approvalRepo = approvalRepo;
        this.generationRepo = generationRepo;
        this.auditService = auditService;
        this.broadcaster = broadcaster;
        this.currentUser = currentUser;
        this.disputeRules = disputeRules;
    }

    /** Ticket states from which a human may legitimately approve/manual-reply (§B fix). */
    private static final java.util.Set<TicketStatus> APPROVABLE =
            java.util.EnumSet.of(TicketStatus.IN_PROGRESS, TicketStatus.ESCALATED, TicketStatus.REOPENED);

    private void assertApprovable(Ticket ticket) {
        if (!APPROVABLE.contains(ticket.getStatus())) {
            throw new BusinessException("Ticket " + ticket.getTicketNumber()
                    + " is not awaiting approval (status " + ticket.getStatus() + ")");
        }
    }

    /**
     * §11.2 level-based authority: the operator's tier must be at least the
     * policy's {@code min_approver_level}. Unauthenticated (permit-all dev mode)
     * passes; non-approver roles (COMPLIANCE/AUDITOR) are rejected upstream by
     * route rules and here as defence in depth.
     */
    private void assertApproverLevel(ApprovalPolicy policy, boolean highValueDispute) {
        if (!currentUser.isAuthenticated()) {
            return;   // permit-all dev mode
        }
        Level level = currentUser.currentLevel();
        if (level == null) {
            throw new BusinessException("Your role cannot approve customer replies");
        }
        Level required = policy.getMinApproverLevel() == null ? Level.MONITORING : policy.getMinApproverLevel();
        if (highValueDispute) {
            required = Level.TECH;   // §12 dispute > ₹50K → Tech authority
        }
        if (!level.isAtLeast(required)) {
            throw new BusinessException("This category requires " + required
                    + " approval authority; your level is " + level);
        }
    }

    /** Approve & Send (A) — with optional agent edit and 2-eye gating (§11.1, §11.3). */
    @Transactional
    public ApprovalOutcome approve(UUID ticketId, UUID decisionBy, String editedBody, boolean manualOverride) {
        Ticket ticket = ticketService.require(ticketId);
        assertApprovable(ticket);   // §B fix: reject a second approve on an already-sending/resolved ticket
        TicketMessage draft = latestDraft(ticket.getId());
        String originalBody = draft.getBodyRedacted();
        boolean edited = editedBody != null && !editedBody.isBlank() && !editedBody.equals(originalBody);
        String finalBody = edited ? editedBody : originalBody;

        if (edited) {
            draft.setBodyRedacted(finalBody);
            messageRepo.save(draft);
        }

        ApprovalPolicy policy = policyService.forCategory(ticket.getCategoryCode());
        boolean highValueDispute = disputeRules.isHighValueDispute(ticket);
        assertApproverLevel(policy, highValueDispute);
        ApprovalRecord record = newRecord(ticket, "APPROVE_SEND", decisionBy, edited ? finalBody : null, null);
        record.setManualOverride(manualOverride);
        approvalRepo.save(record);

        if (edited) {
            GenerationRecord gen = latestDraftGeneration(ticket.getId());
            feedbackService.captureAgentEdit(ticket.getId(), gen == null ? null : gen.getId(),
                    record.getId(), decisionBy, originalBody, finalBody);
        }

        if (policy.isRequiresTwoEye() || highValueDispute) {
            ticketService.transition(ticket, TicketStatus.PENDING_SECOND_APPROVAL);
            ticketService.save(ticket);
            audit(decisionBy, "APPROVE_PENDING_2EYE", ticket);
            broadcaster.broadcast("approval", "approval.2eye_required",
                    Map.of("ticketId", ticket.getId().toString()));
            return new ApprovalOutcome("PENDING_SECOND_APPROVAL", null, true,
                    "Second approver required before sending.");
        }

        return scheduleAndRespond(ticket, finalBody, decisionBy, "APPROVE_SEND");
    }

    /** Send for Manual Reply (M) — discard the AI draft, send the agent's text (§11.1). */
    @Transactional
    public ApprovalOutcome manual(UUID ticketId, UUID decisionBy, String body) {
        if (body == null || body.isBlank()) {
            throw new BusinessException("Manual reply body is required");
        }
        Ticket ticket = ticketService.require(ticketId);
        assertApprovable(ticket);
        assertApproverLevel(policyService.forCategory(ticket.getCategoryCode()), disputeRules.isHighValueDispute(ticket));
        ApprovalRecord record = newRecord(ticket, "MANUAL_REPLY", decisionBy, body, "manual_reply");
        approvalRepo.save(record);
        return scheduleAndRespond(ticket, body, decisionBy, "MANUAL_REPLY");
    }

    /** Escalate (E) — move up the 3-tier ladder (§6.3, §11.1). */
    @Transactional
    public ApprovalOutcome escalate(UUID ticketId, UUID decisionBy, String reason) {
        Ticket ticket = ticketService.require(ticketId);
        Level nextLevel = (ticket.getAssignedLevel() == null ? Level.MONITORING : ticket.getAssignedLevel()).next();

        ApprovalRecord record = newRecord(ticket, "ESCALATE", decisionBy, null, reason);
        record.setRequiredLevel(nextLevel.name());
        approvalRepo.save(record);

        ticketService.transition(ticket, TicketStatus.ESCALATED);
        ticket.setAssignedLevel(nextLevel);
        ticketService.save(ticket);
        ticketService.transition(ticket, TicketStatus.IN_PROGRESS);
        ticketService.save(ticket);

        audit(decisionBy, "ESCALATED_TO_" + nextLevel.name(), ticket);
        broadcaster.broadcast("approval", "approval.assigned",
                Map.of("ticketId", ticket.getId().toString(), "level", nextLevel.name()));
        return new ApprovalOutcome("IN_PROGRESS", null, false, "Escalated to " + nextLevel.name());
    }

    /** Second approver co-signs (§11.3) — releases the held send. */
    @Transactional
    public ApprovalOutcome coSign(UUID ticketId, UUID secondApproverId) {
        Ticket ticket = ticketService.require(ticketId);
        if (ticket.getStatus() != TicketStatus.PENDING_SECOND_APPROVAL) {
            throw new BusinessException("Ticket is not awaiting a second approval");
        }
        // 2-eye co-sign is a Tech-tier authority (§11.3).
        if (currentUser.isAuthenticated()
                && (currentUser.currentLevel() == null || !currentUser.currentLevel().isAtLeast(Level.TECH))) {
            throw new BusinessException("Second approval (co-sign) requires TECH authority");
        }

        // §11.3 hard gate: the second approver must be a DIFFERENT person from the first.
        UUID firstApprover = approvalRepo.findByTicketIdOrderByDecisionAtDesc(ticket.getId()).stream()
                .filter(r -> "APPROVE_SEND".equals(r.getAction()))
                .map(ApprovalRecord::getDecisionBy)
                .findFirst().orElse(null);
        if (firstApprover != null && firstApprover.equals(secondApproverId)) {
            throw new BusinessException("Two-eye review requires a different second approver");
        }

        TicketMessage draft = latestDraft(ticket.getId());

        List<ApprovalRecord> records = approvalRepo.findByTicketIdOrderByDecisionAtDesc(ticket.getId());
        if (!records.isEmpty()) {
            ApprovalRecord first = records.get(0);
            first.setSecondApproverId(secondApproverId);
            first.setSecondApprovalAt(Instant.now());
            approvalRepo.save(first);
        }
        approvalRepo.save(newRecord(ticket, "CO_SIGN", secondApproverId, null, null));

        return scheduleAndRespond(ticket, draft.getBodyRedacted(), secondApproverId, "CO_SIGN");
    }

    /** Second approver rejects (§11.3) — back to the first approver at Monitoring/in-progress. */
    @Transactional
    public ApprovalOutcome reject(UUID ticketId, UUID secondApproverId, String reason) {
        Ticket ticket = ticketService.require(ticketId);
        if (ticket.getStatus() != TicketStatus.PENDING_SECOND_APPROVAL) {
            throw new BusinessException("Ticket is not awaiting a second approval");
        }
        ApprovalRecord record = newRecord(ticket, "REJECT", secondApproverId, null, reason);
        approvalRepo.save(record);

        ticketService.transition(ticket, TicketStatus.IN_PROGRESS);
        ticketService.save(ticket);
        audit(secondApproverId, "TWO_EYE_REJECTED", ticket);
        broadcaster.broadcast("approval", "approval.rejected",
                Map.of("ticketId", ticket.getId().toString(), "reason", reason == null ? "" : reason));
        return new ApprovalOutcome("IN_PROGRESS", null, false, "Rejected: returned to first approver.");
    }

    /** Undo within the 5-second window (§11.4). */
    @Transactional
    public boolean undo(UUID ticketId, String undoToken) {
        return deliveryService.undo(ticketId, undoToken);
    }

    // --- helpers -------------------------------------------------------------

    private ApprovalOutcome scheduleAndRespond(Ticket ticket, String finalBody, UUID decisionBy, String action) {
        ticketService.transition(ticket, TicketStatus.PENDING_SEND);
        ticketService.save(ticket);
        String subject = "Re: your credit-card query [" + ticket.getTicketNumber() + "]";
        String undoToken = deliveryService.scheduleApprovedSend(new SendCommand(
                ticket.getId(), ticket.getCustomerEmail(), subject, finalBody, ticket.getConversationId(), decisionBy));
        audit(decisionBy, action, ticket);
        broadcaster.broadcast("inbox", "ticket.status_changed",
                Map.of("ticketId", ticket.getId().toString(), "status", "PENDING_SEND"));
        return new ApprovalOutcome("PENDING_SEND", undoToken, false, "Sending in a few seconds — click Undo to cancel.");
    }

    private ApprovalRecord newRecord(Ticket ticket, String action, UUID decisionBy, String editedBody, String reason) {
        ApprovalRecord record = new ApprovalRecord();
        record.setTicketId(ticket.getId());
        record.setAction(action);
        record.setDecisionBy(decisionBy);
        record.setRequiredLevel(ticket.getAssignedLevel() == null ? null : ticket.getAssignedLevel().name());
        record.setEditedBody(editedBody);
        record.setDecisionReason(reason);
        return record;
    }

    private TicketMessage latestDraft(UUID ticketId) {
        List<TicketMessage> drafts = messageRepo.findByTicketIdAndAiDraftTrueOrderByCreatedAtDesc(ticketId);
        if (drafts.isEmpty()) {
            throw new BusinessException("No AI draft to approve for ticket " + ticketId);
        }
        return drafts.get(0);
    }

    private GenerationRecord latestDraftGeneration(UUID ticketId) {
        return generationRepo.findByTicketIdOrderByGeneratedAtDesc(ticketId).stream()
                .filter(g -> "DRAFT".equals(g.getPurpose()) || "REFORMAT".equals(g.getPurpose()))
                .findFirst().orElse(null);
    }

    private void audit(UUID actor, String action, Ticket ticket) {
        auditService.record(actor, "user", action, "ticket", ticket.getId().toString(),
                Map.of("ticketNumber", ticket.getTicketNumber(), "status", ticket.getStatus().name()));
    }
}
