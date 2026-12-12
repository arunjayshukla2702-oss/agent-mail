package com.bank.mail.generation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** DB-versioned, compliance-approved prompt template (§7.5). */
@Entity
@Table(name = "prompt_template")
public class PromptTemplate {

    @Id
    @Column(name = "id", nullable = false)
    private String id;

    @Column(name = "category_code", nullable = false)
    private String categoryCode;

    @Column(name = "sub_category_code")
    private String subCategoryCode;

    @Column(name = "version", nullable = false)
    private String version;

    @Column(name = "system_prompt", nullable = false)
    private String systemPrompt;

    @Column(name = "user_template", nullable = false)
    private String userTemplate;

    @Column(name = "tone_profile")
    private String toneProfile;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    @Column(name = "created_by")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "approved_by")
    private UUID approvedBy;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getSubCategoryCode() { return subCategoryCode; }
    public void setSubCategoryCode(String subCategoryCode) { this.subCategoryCode = subCategoryCode; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getSystemPrompt() { return systemPrompt; }
    public void setSystemPrompt(String systemPrompt) { this.systemPrompt = systemPrompt; }
    public String getUserTemplate() { return userTemplate; }
    public void setUserTemplate(String userTemplate) { this.userTemplate = userTemplate; }
    public String getToneProfile() { return toneProfile; }
    public void setToneProfile(String toneProfile) { this.toneProfile = toneProfile; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getApprovedAt() { return approvedAt; }
    public void setApprovedAt(Instant approvedAt) { this.approvedAt = approvedAt; }
    public UUID getApprovedBy() { return approvedBy; }
    public void setApprovedBy(UUID approvedBy) { this.approvedBy = approvedBy; }
}
