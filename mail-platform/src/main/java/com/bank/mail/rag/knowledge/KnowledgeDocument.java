package com.bank.mail.rag.knowledge;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The unit of governance for the RAG corpus (§7.3). A document is chunked + embedded
 * into {@code knowledge_chunk} rows that inherit its {@link Status}; only ACTIVE
 * documents' chunks ground customer replies. Two ingestion sources share one core:
 * {@code pipeline} (authoritative bulk ETL) and {@code upload}/{@code manual}
 * (governed curation by COMPLIANCE/ADMIN via the UI).
 */
@Entity
@Table(name = "knowledge_document")
public class KnowledgeDocument {

    public enum Status { DRAFT, ACTIVE, RETIRED }

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "category_code")
    private String categoryCode;

    @Column(name = "language")
    private String language = "en";

    @Column(name = "source", nullable = false)
    private String source;              // upload | pipeline | manual

    @Column(name = "source_ref")
    private String sourceRef;

    @Column(name = "version", nullable = false)
    private int version = 1;

    @Column(name = "status", nullable = false)
    private String status = Status.DRAFT.name();

    @Column(name = "effective_date")
    private LocalDate effectiveDate;

    @Column(name = "content")
    private String content;

    @Column(name = "chunk_count", nullable = false)
    private int chunkCount;

    @Column(name = "created_by")
    private UUID createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Column(name = "activated_by")
    private UUID activatedBy;

    @Column(name = "activated_at")
    private Instant activatedAt;

    @Column(name = "retired_at")
    private Instant retiredAt;

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getSourceRef() { return sourceRef; }
    public void setSourceRef(String sourceRef) { this.sourceRef = sourceRef; }
    public int getVersion() { return version; }
    public void setVersion(int version) { this.version = version; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDate getEffectiveDate() { return effectiveDate; }
    public void setEffectiveDate(LocalDate effectiveDate) { this.effectiveDate = effectiveDate; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public int getChunkCount() { return chunkCount; }
    public void setChunkCount(int chunkCount) { this.chunkCount = chunkCount; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public UUID getActivatedBy() { return activatedBy; }
    public void setActivatedBy(UUID activatedBy) { this.activatedBy = activatedBy; }
    public Instant getActivatedAt() { return activatedAt; }
    public void setActivatedAt(Instant activatedAt) { this.activatedAt = activatedAt; }
    public Instant getRetiredAt() { return retiredAt; }
    public void setRetiredAt(Instant retiredAt) { this.retiredAt = retiredAt; }
}
