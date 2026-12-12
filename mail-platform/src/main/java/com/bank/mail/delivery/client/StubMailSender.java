package com.bank.mail.delivery.client;

import com.bank.mail.ingestion.mailbox.MailboxStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Default mail sender — used while Microsoft Graph is disabled. Logs the send and
 * records it into the dummy mailbox's SENT folder so the demo shows a complete
 * inbox→reply round-trip. Activated when {@code app.graph.enabled} is false.
 */
@Component
@ConditionalOnProperty(name = "app.graph.enabled", havingValue = "false", matchIfMissing = true)
public class StubMailSender implements MailSender {

    private static final Logger log = LoggerFactory.getLogger(StubMailSender.class);

    private final ObjectProvider<MailboxStore> mailboxStore;

    public StubMailSender(ObjectProvider<MailboxStore> mailboxStore) {
        this.mailboxStore = mailboxStore;
    }

    @Override
    public String send(String to, String subject, String body, String conversationId) {
        String messageId = "stub-" + UUID.randomUUID();
        log.info("[STUB SEND] to={} subject='{}' conversation={} messageId={}\n{}",
                to, subject, conversationId, messageId, body);
        MailboxStore store = mailboxStore.getIfAvailable();
        if (store != null) {
            store.recordSent(to, subject, body, conversationId);
        }
        return messageId;
    }
}
