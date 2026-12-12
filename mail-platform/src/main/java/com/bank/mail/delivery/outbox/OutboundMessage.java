package com.bank.mail.delivery.outbox;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/**
 * Transactional-outbox row for one outbound customer email (§B fix). Committed in
 * the same transaction as the ticket state change; dispatched out-of-band by
 * {@link OutboxRelay} so no send ever runs inside a business transaction.
 */
@Entity
@Table(name = "outbound_message")
public class OutboundMessage {

    public enum Status { PENDING, SENDING, SENT, CANCELLED, FAILED }

    @Id
    @UuidGenerator
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @Column(name = "ticket_id", nullable = false)
    private UUID ticketId;

    @Column(name = "outbound_key", unique = true, nullable = false)
    private String outboundKey;

    @Column(name = "recipient", nullable = false)
    private String recipient;

    @Column(name = "subject")
    private String subject;

    @Column(name = "body", nullable = false)
    private String body;

    @Column(name = "conversation_id")
    private String conversationId;

    @Column(name = "kind", nullable = false)
    private String kind;

    @Column(name = "sender_type", nullable = false)
    private String senderType;

    @Column(name = "decision_by")
    private UUID decisionBy;

    @Column(name = "draft_message_id")
    private UUID draftMessageId;

    @Column(name = "resolve_on_send", nullable = false)
    private boolean resolveOnSend = true;

    @Column(name = "status", nullable = false)
    private String status = Status.PENDING.name();

    @Column(name = "undo_token")
    private String undoToken;

    @Column(name = "send_after", nullable = false)
    private Instant sendAfter;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "provider_message_id")
    private String providerMessageId;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    public UUID getId() { return id; }
    public UUID getTicketId() { return ticketId; }
    public void setTicketId(UUID ticketId) { this.ticketId = ticketId; }
    public String getOutboundKey() { return outboundKey; }
    public void setOutboundKey(String outboundKey) { this.outboundKey = outboundKey; }
    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public String getConversationId() { return conversationId; }
    public void setConversationId(String conversationId) { this.conversationId = conversationId; }
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }
    public String getSenderType() { return senderType; }
    public void setSenderType(String senderType) { this.senderType = senderType; }
    public UUID getDecisionBy() { return decisionBy; }
    public void setDecisionBy(UUID decisionBy) { this.decisionBy = decisionBy; }
    public UUID getDraftMessageId() { return draftMessageId; }
    public void setDraftMessageId(UUID draftMessageId) { this.draftMessageId = draftMessageId; }
    public boolean isResolveOnSend() { return resolveOnSend; }
    public void setResolveOnSend(boolean resolveOnSend) { this.resolveOnSend = resolveOnSend; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getUndoToken() { return undoToken; }
    public void setUndoToken(String undoToken) { this.undoToken = undoToken; }
    public Instant getSendAfter() { return sendAfter; }
    public void setSendAfter(Instant sendAfter) { this.sendAfter = sendAfter; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public String getLastError() { return lastError; }
    public void setLastError(String lastError) { this.lastError = lastError; }
    public String getProviderMessageId() { return providerMessageId; }
    public void setProviderMessageId(String providerMessageId) { this.providerMessageId = providerMessageId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSentAt() { return sentAt; }
    public void setSentAt(Instant sentAt) { this.sentAt = sentAt; }
}
