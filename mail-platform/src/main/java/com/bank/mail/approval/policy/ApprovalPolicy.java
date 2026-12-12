package com.bank.mail.approval.policy;

import com.bank.mail.approval.mode.OperationMode;
import com.bank.mail.ticket.domain.Level;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** DB-driven approval matrix row (§12). */
@Entity
@Table(name = "approval_policy")
public class ApprovalPolicy {

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "category_code", nullable = false)
    private String categoryCode;

    @Column(name = "sub_category_code")
    private String subCategoryCode;

    @Column(name = "auto_ack", nullable = false)
    private boolean autoAck = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "default_mode", nullable = false)
    private OperationMode defaultMode = OperationMode.MANUAL;

    @Column(name = "auto_confidence_threshold", nullable = false)
    private BigDecimal autoConfidenceThreshold = new BigDecimal("0.90");

    @Enumerated(EnumType.STRING)
    @Column(name = "max_mode_allowed", nullable = false)
    private OperationMode maxModeAllowed = OperationMode.AUTO;

    @Enumerated(EnumType.STRING)
    @Column(name = "min_approver_level")
    private Level minApproverLevel;

    @Column(name = "requires_two_eye", nullable = false)
    private boolean requiresTwoEye;

    @Column(name = "reopen_window_days", nullable = false)
    private int reopenWindowDays = 30;

    @Column(name = "sla_hours")
    private Integer slaHours;

    @Column(name = "updated_by")
    private UUID updatedBy;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "approved_by_compliance")
    private UUID approvedByCompliance;

    @Column(name = "approved_at")
    private Instant approvedAt;

    public UUID getId() { return id; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getSubCategoryCode() { return subCategoryCode; }
    public void setSubCategoryCode(String subCategoryCode) { this.subCategoryCode = subCategoryCode; }
    public boolean isAutoAck() { return autoAck; }
    public void setAutoAck(boolean autoAck) { this.autoAck = autoAck; }
    public OperationMode getDefaultMode() { return defaultMode; }
    public void setDefaultMode(OperationMode defaultMode) { this.defaultMode = defaultMode; }
    public BigDecimal getAutoConfidenceThreshold() { return autoConfidenceThreshold; }
    public void setAutoConfidenceThreshold(BigDecimal v) { this.autoConfidenceThreshold = v; }
    public OperationMode getMaxModeAllowed() { return maxModeAllowed; }
    public void setMaxModeAllowed(OperationMode maxModeAllowed) { this.maxModeAllowed = maxModeAllowed; }
    public Level getMinApproverLevel() { return minApproverLevel; }
    public void setMinApproverLevel(Level minApproverLevel) { this.minApproverLevel = minApproverLevel; }
    public boolean isRequiresTwoEye() { return requiresTwoEye; }
    public void setRequiresTwoEye(boolean requiresTwoEye) { this.requiresTwoEye = requiresTwoEye; }
    public int getReopenWindowDays() { return reopenWindowDays; }
    public void setReopenWindowDays(int reopenWindowDays) { this.reopenWindowDays = reopenWindowDays; }
    public Integer getSlaHours() { return slaHours; }
    public void setSlaHours(Integer slaHours) { this.slaHours = slaHours; }
    public UUID getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(UUID updatedBy) { this.updatedBy = updatedBy; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    public UUID getApprovedByCompliance() { return approvedByCompliance; }
    public void setApprovedByCompliance(UUID approvedByCompliance) { this.approvedByCompliance = approvedByCompliance; }
    public Instant getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
}
