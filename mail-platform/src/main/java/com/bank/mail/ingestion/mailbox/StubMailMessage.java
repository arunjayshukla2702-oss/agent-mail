package com.bank.mail.ingestion.mailbox;

import java.time.Instant;

/**
 * One message inside the dummy Outlook shared mailbox (test harness for §5).
 * {@code intendedCategory} is the ground-truth label the generator assigned —
 * used by the test harness to score classification accuracy after ingestion.
 */
public class StubMailMessage {

    public enum Folder { INBOX, SENT }

    private String internetMessageId;
    private String conversationId;
    private String from;
    private String fromName;
    private String to;
    private String subject;
    private String body;
    private Instant receivedAt;
    private boolean read;
    private Folder folder = Folder.INBOX;
    private String intendedCategory;   // ground truth for accuracy scoring (null for real mail)

    public String getInternetMessageId() { return internetMessageId; }
    public void setInternetMessageId(String v) { this.internetMessageId = v; }
    public String getConversationId() { return conversationId; }
    public void setConversationId(String v) { this.conversationId = v; }
    public String getFrom() { return from; }
    public void setFrom(String from) { this.from = from; }
    public String getFromName() { return fromName; }
    public void setFromName(String fromName) { this.fromName = fromName; }
    public String getTo() { return to; }
    public void setTo(String to) { this.to = to; }
    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }
    public Instant getReceivedAt() { return receivedAt; }
    public void setReceivedAt(Instant receivedAt) { this.receivedAt = receivedAt; }
    public boolean isRead() { return read; }
    public void setRead(boolean read) { this.read = read; }
    public Folder getFolder() { return folder; }
    public void setFolder(Folder folder) { this.folder = folder; }
    public String getIntendedCategory() { return intendedCategory; }
    public void setIntendedCategory(String intendedCategory) { this.intendedCategory = intendedCategory; }
}
