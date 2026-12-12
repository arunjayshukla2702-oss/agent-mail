package com.bank.mail.ingestion.mailbox;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The dummy Outlook shared mailbox ({@code support.cards@pnb.bank} in the demo).
 * In-memory: INBOX holds generated customer mail (read/unread), SENT records every
 * outbound reply the platform "sends". The poller drains unread INBOX messages
 * through the real ingestion pipeline, exactly like the Graph polling fallback (§5.1).
 */
@Component
public class MailboxStore {

    private final List<StubMailMessage> messages = new CopyOnWriteArrayList<>();

    public void addInbound(List<StubMailMessage> mails) {
        messages.addAll(mails);
    }

    /** Oldest-first unread INBOX messages, up to {@code limit}. */
    public List<StubMailMessage> unread(int limit) {
        return messages.stream()
                .filter(m -> m.getFolder() == StubMailMessage.Folder.INBOX && !m.isRead())
                .sorted(Comparator.comparing(StubMailMessage::getReceivedAt))
                .limit(limit)
                .toList();
    }

    public void markRead(String internetMessageId) {
        messages.stream()
                .filter(m -> internetMessageId.equals(m.getInternetMessageId()))
                .forEach(m -> m.setRead(true));
    }

    /** Record an outbound reply into SENT (called by the stub mail sender). */
    public void recordSent(String to, String subject, String body, String conversationId) {
        StubMailMessage sent = new StubMailMessage();
        sent.setInternetMessageId("sent-" + UUID.randomUUID());
        sent.setConversationId(conversationId);
        sent.setFrom("support.cards@pnb.bank");
        sent.setFromName("PNB Card Services");
        sent.setTo(to);
        sent.setSubject(subject);
        sent.setBody(body);
        sent.setReceivedAt(Instant.now());
        sent.setRead(true);
        sent.setFolder(StubMailMessage.Folder.SENT);
        messages.add(sent);
    }

    public List<StubMailMessage> inbox() {
        return folder(StubMailMessage.Folder.INBOX);
    }

    public List<StubMailMessage> sent() {
        return folder(StubMailMessage.Folder.SENT);
    }

    public Map<String, Object> counts() {
        long inbox = messages.stream().filter(m -> m.getFolder() == StubMailMessage.Folder.INBOX).count();
        long unread = messages.stream()
                .filter(m -> m.getFolder() == StubMailMessage.Folder.INBOX && !m.isRead()).count();
        long sent = messages.stream().filter(m -> m.getFolder() == StubMailMessage.Folder.SENT).count();
        return Map.of("inbox", inbox, "unread", unread, "sent", sent);
    }

    public void clear() {
        messages.clear();
    }

    private List<StubMailMessage> folder(StubMailMessage.Folder folder) {
        List<StubMailMessage> out = new ArrayList<>(messages.stream()
                .filter(m -> m.getFolder() == folder)
                .sorted(Comparator.comparing(StubMailMessage::getReceivedAt).reversed())
                .toList());
        return out;
    }
}
