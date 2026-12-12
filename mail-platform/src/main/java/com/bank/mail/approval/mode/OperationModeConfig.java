package com.bank.mail.approval.mode;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Per-category operation-mode config (§11A.5). */
@Entity
@Table(name = "operation_mode_config")
public class OperationModeConfig {

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "category_code", nullable = false)
    private String categoryCode;

    @Column(name = "sub_category_code")
    private String subCategoryCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "mode", nullable = false)
    private OperationMode mode = OperationMode.MANUAL;

    @Column(name = "auto_confidence_threshold", nullable = false)
    private BigDecimal autoConfidenceThreshold = new BigDecimal("0.90");

    @Column(name = "promoted_at")
    private Instant promotedAt;

    @Column(name = "promoted_by")
    private UUID promotedBy;

    @Column(name = "approved_by_compliance")
    private UUID approvedByCompliance;

    @Column(name = "shadow_until")
    private Instant shadowUntil;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metrics_snapshot")
    private Map<String, Object> metricsSnapshot;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    public UUID getId() { return id; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getSubCategoryCode() { return subCategoryCode; }
    public void setSubCategoryCode(String subCategoryCode) { this.subCategoryCode = subCategoryCode; }
    public OperationMode getMode() { return mode; }
    public void setMode(OperationMode mode) { this.mode = mode; }
    public BigDecimal getAutoConfidenceThreshold() { return autoConfidenceThreshold; }
    public void setAutoConfidenceThreshold(BigDecimal v) { this.autoConfidenceThreshold = v; }
    public Instant getPromotedAt() { return promotedAt; }
    public void setPromotedAt(Instant promotedAt) { this.promotedAt = promotedAt; }
    public UUID getPromotedBy() { return promotedBy; }
    public void setPromotedBy(UUID promotedBy) { this.promotedBy = promotedBy; }
    public UUID getApprovedByCompliance() { return approvedByCompliance; }
    public void setApprovedByCompliance(UUID approvedByCompliance) { this.approvedByCompliance = approvedByCompliance; }
    public Instant getShadowUntil() { return shadowUntil; }
    public void setShadowUntil(Instant shadowUntil) { this.shadowUntil = shadowUntil; }
    public Map<String, Object> getMetricsSnapshot() { return metricsSnapshot; }
    public void setMetricsSnapshot(Map<String, Object> metricsSnapshot) { this.metricsSnapshot = metricsSnapshot; }
    public Instant getUpdatedAt() { return updatedAt; }
}
