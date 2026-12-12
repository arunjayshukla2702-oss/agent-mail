package com.bank.mail.tracker.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Immutable record of every LLM call — audit + training signal (§8.2). */
@Entity
@Table(name = "generation_record")
public class GenerationRecord {

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "ticket_id")
    private UUID ticketId;

    @Column(name = "message_id")
    private UUID messageId;

    @Column(name = "purpose")
    private String purpose;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "retrieval_chunks")
    private Map<String, Object> retrievalChunks;

    @Column(name = "prompt_template_id")
    private String promptTemplateId;

    @Column(name = "prompt_template_version")
    private String promptTemplateVersion;

    @Column(name = "prompt_hash")
    private String promptHash;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "live_data_snapshot")
    private Map<String, Object> liveDataSnapshot;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "tool_calls")
    private Map<String, Object> toolCalls;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "llm_request_redacted")
    private Map<String, Object> llmRequestRedacted;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "llm_response")
    private Map<String, Object> llmResponse;

    @Column(name = "confidence")
    private BigDecimal confidence;

    @Column(name = "grounding_score")
    private BigDecimal groundingScore;

    @Column(name = "pii_safe")
    private Boolean piiSafe;

    @Column(name = "tone_match")
    private Boolean toneMatch;

    @Column(name = "token_input")
    private Integer tokenInput;

    @Column(name = "token_output")
    private Integer tokenOutput;

    @Column(name = "cost_inr")
    private BigDecimal costInr;

    @Column(name = "llm_provider")
    private String llmProvider;

    @Column(name = "llm_model")
    private String llmModel;

    @CreationTimestamp
    @Column(name = "generated_at", updatable = false)
    private Instant generatedAt;

    @Column(name = "generation_latency_ms")
    private Integer generationLatencyMs;

    public UUID getId() { return id; }
    public UUID getTicketId() { return ticketId; }
    public void setTicketId(UUID ticketId) { this.ticketId = ticketId; }
    public UUID getMessageId() { return messageId; }
    public void setMessageId(UUID messageId) { this.messageId = messageId; }
    public String getPurpose() { return purpose; }
    public void setPurpose(String purpose) { this.purpose = purpose; }
    public Map<String, Object> getRetrievalChunks() { return retrievalChunks; }
    public void setRetrievalChunks(Map<String, Object> v) { this.retrievalChunks = v; }
    public String getPromptTemplateId() { return promptTemplateId; }
    public void setPromptTemplateId(String v) { this.promptTemplateId = v; }
    public String getPromptTemplateVersion() { return promptTemplateVersion; }
    public void setPromptTemplateVersion(String v) { this.promptTemplateVersion = v; }
    public String getPromptHash() { return promptHash; }
    public void setPromptHash(String promptHash) { this.promptHash = promptHash; }
    public Map<String, Object> getLiveDataSnapshot() { return liveDataSnapshot; }
    public void setLiveDataSnapshot(Map<String, Object> v) { this.liveDataSnapshot = v; }
    public Map<String, Object> getToolCalls() { return toolCalls; }
    public void setToolCalls(Map<String, Object> toolCalls) { this.toolCalls = toolCalls; }
    public Map<String, Object> getLlmRequestRedacted() { return llmRequestRedacted; }
    public void setLlmRequestRedacted(Map<String, Object> v) { this.llmRequestRedacted = v; }
    public Map<String, Object> getLlmResponse() { return llmResponse; }
    public void setLlmResponse(Map<String, Object> v) { this.llmResponse = v; }
    public BigDecimal getConfidence() { return confidence; }
    public void setConfidence(BigDecimal confidence) { this.confidence = confidence; }
    public BigDecimal getGroundingScore() { return groundingScore; }
    public void setGroundingScore(BigDecimal v) { this.groundingScore = v; }
    public Boolean getPiiSafe() { return piiSafe; }
    public void setPiiSafe(Boolean piiSafe) { this.piiSafe = piiSafe; }
    public Boolean getToneMatch() { return toneMatch; }
    public void setToneMatch(Boolean toneMatch) { this.toneMatch = toneMatch; }
    public Integer getTokenInput() { return tokenInput; }
    public void setTokenInput(Integer tokenInput) { this.tokenInput = tokenInput; }
    public Integer getTokenOutput() { return tokenOutput; }
    public void setTokenOutput(Integer tokenOutput) { this.tokenOutput = tokenOutput; }
    public BigDecimal getCostInr() { return costInr; }
    public void setCostInr(BigDecimal costInr) { this.costInr = costInr; }
    public String getLlmProvider() { return llmProvider; }
    public void setLlmProvider(String llmProvider) { this.llmProvider = llmProvider; }
    public String getLlmModel() { return llmModel; }
    public void setLlmModel(String llmModel) { this.llmModel = llmModel; }
    public Instant getGeneratedAt() { return generatedAt; }
    public Integer getGenerationLatencyMs() { return generationLatencyMs; }
    public void setGenerationLatencyMs(Integer v) { this.generationLatencyMs = v; }
}
