package com.bank.mail.approval.service;

import com.bank.mail.approval.mode.AutoSendDecider;
import com.bank.mail.approval.mode.OperationMode;
import com.bank.mail.approval.mode.OperationModeService;
import com.bank.mail.approval.policy.ApprovalPolicy;
import com.bank.mail.approval.policy.ApprovalPolicyService;
import com.bank.mail.approval.policy.DisputeRules;
import com.bank.mail.delivery.service.DeliveryService;
import com.bank.mail.generation.domain.GenerationOutcome;
import com.bank.mail.shared.security.CurrentUserService;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.tracker.domain.ApprovalRecord;
import com.bank.mail.tracker.repository.ApprovalRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * The Semi-Auto / Auto decision at the end of the pipeline (§11A). Given a freshly
 * generated draft, it either <b>auto-sends</b> (high-confidence, category promoted,
 * no safety-net trigger) or leaves the ticket in the human queue (Manual, or
 * low-confidence, or a §11A.7 safety net fired).
 */
@Service
public class AutoDispatchService {

    private static final Logger log = LoggerFactory.getLogger(AutoDispatchService.class);

    public enum Result { AUTO_SENT, HUMAN_QUEUE, TWO_EYE_QUEUE }

    private final OperationModeService modeService;
    private final ApprovalPolicyService policyService;
    private final AutoSendDecider decider;
    private final DeliveryService deliveryService;
    private final ApprovalRecordRepository approvalRepo;
    private final DisputeRules disputeRules;

    public AutoDispatchService(OperationModeService modeService, ApprovalPolicyService policyService,
                               AutoSendDecider decider, DeliveryService deliveryService,
                               ApprovalRecordRepository approvalRepo, DisputeRules disputeRules) {
        this.modeService = modeService;
        this.policyService = policyService;
        this.decider = decider;
        this.deliveryService = deliveryService;
        this.approvalRepo = approvalRepo;
        this.disputeRules = disputeRules;
    }

    /**
     * @return AUTO_SENT if the reply was dispatched autonomously; otherwise the
     *         ticket stays queued for a human.
     */
    public Result dispatch(Ticket ticket, GenerationOutcome draft) {
        OperationMode mode = ticket.getOperationMode() == null
                ? modeService.effectiveMode(ticket.getCategoryCode())
                : ticket.getOperationMode();
        ApprovalPolicy policy = policyService.forCategory(ticket.getCategoryCode());
        BigDecimal threshold = modeService.autoThreshold(ticket.getCategoryCode());

        // Safety nets (§11A.7): an unaccepted draft (PII/grounding) or a threatening
        // customer always forces a human back into the loop.
        boolean safetyNet = !draft.accepted() || isThreatening(ticket.getSentiment());

        // §12: a dispute over ₹50,000 is Manual-always with 2-eye, enforced in code.
        boolean twoEye = policy.isRequiresTwoEye() || disputeRules.isHighValueDispute(ticket);

        AutoSendDecider.Decision decision = decider.decide(mode, draft.confidence(), threshold,
                twoEye, safetyNet);

        return switch (decision) {
            case AUTO_SEND -> {
                deliveryService.autoSend(ticket, draft.messageId(), draft.draftText(), CurrentUserService.SYSTEM_ACTOR);
                recordAutoApproval(ticket, draft);
                log.info("Auto-sent reply for ticket {} (mode={}, conf={})",
                        ticket.getTicketNumber(), mode, draft.confidence());
                yield Result.AUTO_SENT;
            }
            case TWO_EYE_REQUIRED -> Result.TWO_EYE_QUEUE;
            default -> Result.HUMAN_QUEUE;
        };
    }

    private void recordAutoApproval(Ticket ticket, GenerationOutcome draft) {
        ApprovalRecord record = new ApprovalRecord();
        record.setTicketId(ticket.getId());
        record.setAction("APPROVE_SEND");
        record.setDecisionBy(CurrentUserService.SYSTEM_ACTOR);
        record.setRequiredLevel(ticket.getAssignedLevel() == null ? null : ticket.getAssignedLevel().name());
        record.setDecisionReason("auto_send");
        record.setManualOverride(false);
        approvalRepo.save(record);
    }

    private boolean isThreatening(String sentiment) {
        return "angry".equals(sentiment) || "threatening".equals(sentiment);
    }
}
