package com.bank.mail.feedback.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/** Promoted, anonymized, compliance-approved training example (§14.2). */
@Entity
@Table(name = "training_example")
public class TrainingExample {

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "category_code")
    private String categoryCode;

    @Column(name = "sub_category_code")
    private String subCategoryCode;

    @Column(name = "language")
    private String language;

    @Column(name = "input_redacted", nullable = false)
    private String inputRedacted;

    @Column(name = "expected_output", nullable = false)
    private String expectedOutput;

    @Column(name = "quality_score")
    private Integer qualityScore;

    @Column(name = "source_feedback_id")
    private UUID sourceFeedbackId;

    @Column(name = "approved_for_training_at")
    private Instant approvedForTrainingAt;

    @Column(name = "approved_by")
    private UUID approvedBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public UUID getId() { return id; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getSubCategoryCode() { return subCategoryCode; }
    public void setSubCategoryCode(String subCategoryCode) { this.subCategoryCode = subCategoryCode; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getInputRedacted() { return inputRedacted; }
    public void setInputRedacted(String inputRedacted) { this.inputRedacted = inputRedacted; }
    public String getExpectedOutput() { return expectedOutput; }
    public void setExpectedOutput(String expectedOutput) { this.expectedOutput = expectedOutput; }
    public Integer getQualityScore() { return qualityScore; }
    public void setQualityScore(Integer qualityScore) { this.qualityScore = qualityScore; }
    public UUID getSourceFeedbackId() { return sourceFeedbackId; }
    public void setSourceFeedbackId(UUID sourceFeedbackId) { this.sourceFeedbackId = sourceFeedbackId; }
    public Instant getApprovedForTrainingAt() { return approvedForTrainingAt; }
    public void setApprovedForTrainingAt(Instant v) { this.approvedForTrainingAt = v; }
    public UUID getApprovedBy() { return approvedBy; }
    public void setApprovedBy(UUID approvedBy) { this.approvedBy = approvedBy; }
    public Instant getCreatedAt() { return createdAt; }
}
