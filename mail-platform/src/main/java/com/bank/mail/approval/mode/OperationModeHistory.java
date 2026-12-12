package com.bank.mail.approval.mode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** Append-only audit of every per-category mode change (§11A.5). */
@Entity
@Table(name = "operation_mode_history")
public class OperationModeHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", updatable = false, nullable = false)
    private Long id;

    @Column(name = "category_code")
    private String categoryCode;

    @Column(name = "old_mode")
    private String oldMode;

    @Column(name = "new_mode")
    private String newMode;

    @Column(name = "changed_by")
    private UUID changedBy;

    @CreationTimestamp
    @Column(name = "changed_at", updatable = false)
    private Instant changedAt;

    @Column(name = "reason")
    private String reason;

    @Column(name = "evidence_url")
    private String evidenceUrl;

    public Long getId() { return id; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getOldMode() { return oldMode; }
    public void setOldMode(String oldMode) { this.oldMode = oldMode; }
    public String getNewMode() { return newMode; }
    public void setNewMode(String newMode) { this.newMode = newMode; }
    public UUID getChangedBy() { return changedBy; }
    public void setChangedBy(UUID changedBy) { this.changedBy = changedBy; }
    public Instant getChangedAt() { return changedAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getEvidenceUrl() { return evidenceUrl; }
    public void setEvidenceUrl(String evidenceUrl) { this.evidenceUrl = evidenceUrl; }
}
