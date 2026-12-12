package com.bank.mail.ticket.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** A single message in a ticket thread (§8.2). Bodies are PII-redacted. */
@Entity
@Table(name = "ticket_message")
public class TicketMessage {

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "ticket_id", nullable = false)
    private UUID ticketId;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false)
    private Direction direction;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender_type", nullable = false)
    private SenderType senderType;

    @Column(name = "sender_id")
    private UUID senderId;

    @Column(name = "body_redacted", nullable = false)
    private String bodyRedacted;

    @Column(name = "body_hash")
    private String bodyHash;

    @Column(name = "is_ai_draft", nullable = false)
    private boolean aiDraft;

    @Column(name = "is_internal_note", nullable = false)
    private boolean internalNote;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attachments_meta")
    private Map<String, Object> attachmentsMeta;

    @Column(name = "sent_at")
    private Instant sentAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getTicketId() { return ticketId; }
    public void setTicketId(UUID ticketId) { this.ticketId = ticketId; }
    public Direction getDirection() { return direction; }
    public void setDirection(Direction direction) { this.direction = direction; }
    public SenderType getSenderType() { return senderType; }
    public void setSenderType(SenderType senderType) { this.senderType = senderType; }
    public UUID getSenderId() { return senderId; }
    public void setSenderId(UUID senderId) { this.senderId = senderId; }
    public String getBodyRedacted() { return bodyRedacted; }
    public void setBodyRedacted(String bodyRedacted) { this.bodyRedacted = bodyRedacted; }
    public String getBodyHash() { return bodyHash; }
    public void setBodyHash(String bodyHash) { this.bodyHash = bodyHash; }
    public boolean isAiDraft() { return aiDraft; }
    public void setAiDraft(boolean aiDraft) { this.aiDraft = aiDraft; }
    public boolean isInternalNote() { return internalNote; }
    public void setInternalNote(boolean internalNote) { this.internalNote = internalNote; }
    public Map<String, Object> getAttachmentsMeta() { return attachmentsMeta; }
    public void setAttachmentsMeta(Map<String, Object> v) { this.attachmentsMeta = v; }
    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }
    public Instant getCreatedAt() { return createdAt; }
}
