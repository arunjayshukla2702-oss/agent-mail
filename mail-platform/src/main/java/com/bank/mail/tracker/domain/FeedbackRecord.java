package com.bank.mail.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Training-signal source (§8.2, §14). */
@Entity
@Table(name = "feedback_record")
public class FeedbackRecord {

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "ticket_id")
    private UUID ticketId;

    @Column(name = "generation_id")
    private UUID generationId;

    @Column(name = "approval_id")
    private UUID approvalId;

    @Column(name = "source", nullable = false)
    private String source;          // agent_edit|customer_csat|customer_re_reply|incident|a_b_test

    @Column(name = "signal_type")
    private String signalType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "signal_value")
    private Map<String, Object> signalValue;

    @Column(name = "captured_by")
    private UUID capturedBy;

    @CreationTimestamp
    @Column(name = "captured_at", updatable = false)
    private Instant capturedAt;

    @Column(name = "used_in_training_at")
    private Instant usedInTrainingAt;

    public UUID getId() { return id; }
    public UUID getTicketId() { return ticketId; }
    public void setTicketId(UUID ticketId) { this.ticketId = ticketId; }
    public UUID getGenerationId() { return generationId; }
    public void setGenerationId(UUID generationId) { this.generationId = generationId; }
    public UUID getApprovalId() { return approvalId; }
    public void setApprovalId(UUID approvalId) { this.approvalId = approvalId; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getSignalType() { return signalType; }
    public void setSignalType(String signalType) { this.signalType = signalType; }
    public Map<String, Object> getSignalValue() { return signalValue; }
    public void setSignalValue(Map<String, Object> signalValue) { this.signalValue = signalValue; }
    public UUID getCapturedBy() { return capturedBy; }
    public void setCapturedBy(UUID capturedBy) { this.capturedBy = capturedBy; }
    public Instant getCapturedAt() { return capturedAt; }
    public Instant getUsedInTrainingAt() { return usedInTrainingAt; }
    public void setUsedInTrainingAt(Instant usedInTrainingAt) { this.usedInTrainingAt = usedInTrainingAt; }
}
