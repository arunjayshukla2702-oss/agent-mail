package com.bank.mail.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/** Every human gate decision (§8.2, §11). */
@Entity
@Table(name = "approval_record")
public class ApprovalRecord {

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "ticket_id", nullable = false)
    private UUID ticketId;

    @Column(name = "generation_id")
    private UUID generationId;

    @Column(name = "action", nullable = false)
    private String action;          // APPROVE_SEND|MANUAL_REPLY|ESCALATE|REJECT|CO_SIGN

    @Column(name = "required_level")
    private String requiredLevel;

    @Column(name = "decision_by", nullable = false)
    private UUID decisionBy;

    @CreationTimestamp
    @Column(name = "decision_at", updatable = false)
    private Instant decisionAt;

    @Column(name = "edited_body")
    private String editedBody;

    @Column(name = "decision_reason")
    private String decisionReason;

    @Column(name = "manual_override", nullable = false)
    private boolean manualOverride;

    @Column(name = "second_approver_id")
    private UUID secondApproverId;

    @Column(name = "second_approval_at")
    private Instant secondApprovalAt;

    public UUID getId() { return id; }
    public UUID getTicketId() { return ticketId; }
    public void setTicketId(UUID ticketId) { this.ticketId = ticketId; }
    public UUID getGenerationId() { return generationId; }
    public void setGenerationId(UUID generationId) { this.generationId = generationId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getRequiredLevel() { return requiredLevel; }
    public void setRequiredLevel(String requiredLevel) { this.requiredLevel = requiredLevel; }
    public UUID getDecisionBy() { return decisionBy; }
    public void setDecisionBy(UUID decisionBy) { this.decisionBy = decisionBy; }
    public Instant getDecisionAt() { return decisionAt; }
    public String getEditedBody() { return editedBody; }
    public void setEditedBody(String editedBody) { this.editedBody = editedBody; }
    public String getDecisionReason() { return decisionReason; }
    public void setDecisionReason(String decisionReason) { this.decisionReason = decisionReason; }
    public boolean isManualOverride() { return manualOverride; }
    public void setManualOverride(boolean manualOverride) { this.manualOverride = manualOverride; }
    public UUID getSecondApproverId() { return secondApproverId; }
    public void setSecondApproverId(UUID secondApproverId) { this.secondApproverId = secondApproverId; }
    public Instant getSecondApprovalAt() { return secondApprovalAt; }
    public void setSecondApprovalAt(Instant secondApprovalAt) { this.secondApprovalAt = secondApprovalAt; }
}
