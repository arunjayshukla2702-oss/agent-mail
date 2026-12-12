package com.bank.mail.delivery.outbox;

import com.bank.mail.shared.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Dispatches the outbound-message outbox out-of-band (§B fix). The actual
 * {@code mailSender.send} runs here — OUTSIDE any business transaction — bracketed
 * by transactional {@code claim} / {@code markSent} / {@code markFailed}. This
 * makes sends: durable across restarts, idempotent (unique key + claim), and
 * retried on failure with backoff. Undo simply flips the row to CANCELLED before
 * it is claimed.
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final OutboxService outbox;
    private final int batch;

    public OutboxRelay(OutboxService outbox, AppProperties props) {
        this.outbox = outbox;
        this.batch = props.getDelivery().getRelayBatch();
    }

    @Scheduled(fixedDelayString = "${app.delivery.relay-ms:1000}")
    public void dispatchDue() {
        outbox.recoverStuck();
        for (UUID id : outbox.findDueIds(batch)) {
            dispatchOne(id);
        }
    }

    private void dispatchOne(UUID id) {
        if (!outbox.claim(id)) {
            return;   // cancelled (undo) or already taken
        }
        OutboundMessage m = outbox.load(id);
        try {
            String providerId = outbox.mailSender()
                    .send(m.getRecipient(), m.getSubject(), m.getBody(), m.getConversationId());
            outbox.markSent(id, providerId);
        } catch (Exception e) {
            log.warn("Outbound send failed for {} (attempt {}): {}", id, m.getAttempts(), e.getMessage());
            outbox.markFailed(id, e.getMessage());
        }
    }
}
