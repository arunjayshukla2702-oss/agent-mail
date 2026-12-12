package com.bank.mail.ticket.domain;

import com.bank.mail.approval.mode.OperationMode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Canonical ticket record (§8.2). */
@Entity
@Table(name = "ticket")
public class Ticket {

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    /** Optimistic lock (§B fix) — blocks concurrent double-approve / lost updates. */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "ticket_number", unique = true, nullable = false)
    private String ticketNumber;

    @Column(name = "conversation_id")
    private String conversationId;

    @Column(name = "internet_message_id")
    private String internetMessageId;

    @Column(name = "customer_id")
    private UUID customerId;

    @jakarta.persistence.Convert(converter = com.bank.mail.shared.security.EncryptedStringConverter.class)
    @Column(name = "customer_email")
    private String customerEmail;

    /** Deterministic HMAC blind index of the email — for thread matching (§16.1). */
    @Column(name = "customer_email_idx")
    private String customerEmailIdx;

    @Column(name = "customer_name_masked")
    private String customerNameMasked;

    @Column(name = "category_code")
    private String categoryCode;

    @Column(name = "sub_category_code")
    private String subCategoryCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority")
    private Priority priority;

    @Column(name = "language")
    private String language;

    @Column(name = "sentiment")
    private String sentiment;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "entities")
    private Map<String, Object> entities;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private TicketStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "assigned_level")
    private Level assignedLevel;

    @Column(name = "assigned_user_id")
    private UUID assignedUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_mode")
    private OperationMode operationMode;

    @Column(name = "confidence")
    private BigDecimal confidence;

    @Column(name = "reopen_count", nullable = false)
    private int reopenCount;

    @Column(name = "opened_at", nullable = false)
    private Instant openedAt;

    @Column(name = "reopened_at")
    private Instant reopenedAt;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "sla_due_at")
    private Instant slaDueAt;

    @Column(name = "sla_breached", nullable = false)
    private boolean slaBreached;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    // --- getters / setters ---------------------------------------------------
    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public String getTicketNumber() { return ticketNumber; }
    public void setTicketNumber(String ticketNumber) { this.ticketNumber = ticketNumber; }
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public String getInternetMessageId() { return internetMessageId; }
    public void setInternetMessageId(String internetMessageId) { this.internetMessageId = internetMessageId; }
    public UUID getCustomerId() { return customerId; }
    public void setCustomerId(UUID customerId) { this.customerId = customerId; }
    public String getCustomerEmail() { return customerEmail; }
    public void setCustomerEmail(String customerEmail) { this.customerEmail = customerEmail; }
    public String getCustomerEmailIdx() { return customerEmailIdx; }
    public void setCustomerEmailIdx(String customerEmailIdx) { this.customerEmailIdx = customerEmailIdx; }
    public String getCustomerNameMasked() { return customerNameMasked; }
    public void setCustomerNameMasked(String v) { this.customerNameMasked = v; }
    public String getCategoryCode() { return categoryCode; }
    public void setCategoryCode(String categoryCode) { this.categoryCode = categoryCode; }
    public String getSubCategoryCode() { return subCategoryCode; }
    public void setSubCategoryCode(String subCategoryCode) { this.subCategoryCode = subCategoryCode; }
    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getSentiment() { return sentiment; }
    public void setSentiment(String sentiment) { this.sentiment = sentiment; }
    public Map<String, Object> getEntities() { return entities; }
    public void setEntities(Map<String, Object> entities) { this.entities = entities; }
    public TicketStatus getStatus() { return status; }
    public void setStatus(TicketStatus status) { this.status = status; }
    public Level getAssignedLevel() { return assignedLevel; }
    public void setAssignedLevel(Level assignedLevel) { this.assignedLevel = assignedLevel; }
    public UUID getAssignedUserId() { return assignedUserId; }
    public void setAssignedUserId(UUID assignedUserId) { this.assignedUserId = assignedUserId; }
    public OperationMode getOperationMode() { return operationMode; }
    public void setOperationMode(OperationMode operationMode) { this.operationMode = operationMode; }
    public BigDecimal getConfidence() { return confidence; }
    public void setConfidence(BigDecimal confidence) { this.confidence = confidence; }
    public int getReopenCount() { return reopenCount; }
    public void setReopenCount(int reopenCount) { this.reopenCount = reopenCount; }
    public Instant getOpenedAt() { return openedAt; }
    public void setOpenedAt(Instant openedAt) { this.openedAt = openedAt; }
    public Instant getReopenedAt() { return reopenedAt; }
    public void setReopenedAt(Instant reopenedAt) { this.reopenedAt = reopenedAt; }
    public Instant getLastMessageAt() { return lastMessageAt; }
    public void setLastMessageAt(Instant lastMessageAt) { this.lastMessageAt = lastMessageAt; }
    public Instant getResolvedAt() { return resolvedAt; }
    public void setResolvedAt(Instant resolvedAt) { this.resolvedAt = resolvedAt; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public Instant getSlaDueAt() { return slaDueAt; }
    public void setSlaDueAt(Instant slaDueAt) { this.slaDueAt = slaDueAt; }
    public boolean isSlaBreached() { return slaBreached; }
    public void setSlaBreached(boolean slaBreached) { this.slaBreached = slaBreached; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
