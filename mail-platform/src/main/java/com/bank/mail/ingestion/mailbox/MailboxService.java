package com.bank.mail.ingestion.mailbox;

import com.bank.mail.ingestion.domain.InboundEmail;
import com.bank.mail.ingestion.domain.IngestionResult;
import com.bank.mail.ingestion.service.IngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Drains the dummy Outlook mailbox through the real ingestion pipeline and scores
 * the run against the generator's ground-truth labels. This is the test harness
 * for "is the flow working properly": it reports classification accuracy,
 * auto-send vs human-queue split, and dedup catches.
 */
@Service
public class MailboxService {

    private static final Logger log = LoggerFactory.getLogger(MailboxService.class);

    private final MailboxStore store;
    private final CustomerMailGenerator generator;
    private final IngestionService ingestionService;

    public MailboxService(MailboxStore store, CustomerMailGenerator generator,
                          IngestionService ingestionService) {
        this.store = store;
        this.generator = generator;
        this.ingestionService = ingestionService;
    }

    /** Seed the mailbox with generated customer mail. */
    public int seed(int count, long seed) {
        List<StubMailMessage> mails = generator.generate(count, seed);
        store.addInbound(mails);
        log.info("Seeded {} customer mails into the stub mailbox", mails.size());
        return mails.size();
    }

    /**
     * Process up to {@code max} unread mails through the pipeline; return run stats.
     * Synchronized: the scheduled poller and a manual "Process now" may fire together —
     * serializing avoids double-reading the same unread batch (dedup would still catch
     * it, but there is no reason to pay double LLM calls).
     */
    public synchronized Map<String, Object> pump(int max) {
        List<StubMailMessage> batch = store.unread(max);
        int processed = 0, autoSent = 0, humanQueue = 0, twoEye = 0, duplicates = 0, appended = 0, reopened = 0;
        int scored = 0, correct = 0, failed = 0;

        for (StubMailMessage mail : batch) {
            IngestionResult result;
            try {
                result = ingestionService.ingest(toInbound(mail));
            } catch (Exception e) {
                // §15.1 #1: no silent failure — the mail stays UNREAD and will be
                // retried by the next poll / the 2-hourly reconciliation sweep.
                failed++;
                log.warn("Ingestion failed for {} ({}); mail left unread for retry",
                        mail.getInternetMessageId(), e.getMessage());
                continue;
            }
            store.markRead(mail.getInternetMessageId());
            processed++;

            if (result.duplicate()) {
                duplicates++;
                continue;
            }
            switch (result.action()) {
                case "APPEND" -> appended++;
                case "REOPEN" -> reopened++;
                default -> { }
            }
            if (result.autoSent()) {
                autoSent++;
            } else if ("TWO_EYE_QUEUE".equals(result.dispatch())) {
                twoEye++;
            } else {
                humanQueue++;
            }
            // score classification against the generator's ground truth
            if (mail.getIntendedCategory() != null && result.categoryCode() != null
                    && !"APPEND".equals(result.action())) {
                scored++;
                if (mail.getIntendedCategory().equals(result.categoryCode())) {
                    correct++;
                }
            }
        }

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("processed", processed);
        stats.put("failedForRetry", failed);
        stats.put("autoSent", autoSent);
        stats.put("humanQueue", humanQueue);
        stats.put("twoEyeQueue", twoEye);
        stats.put("duplicatesCaught", duplicates);
        stats.put("threadAppends", appended);
        stats.put("reopened", reopened);
        stats.put("classificationScored", scored);
        stats.put("classificationCorrect", correct);
        stats.put("classificationAccuracy", scored == 0 ? null
                : Math.round(1000.0 * correct / scored) / 10.0);
        stats.put("remainingUnread", store.counts().get("unread"));
        log.info("Mailbox pump: {}", stats);
        return stats;
    }

    private InboundEmail toInbound(StubMailMessage m) {
        return new InboundEmail(m.getFrom(), m.getFromName(), m.getSubject(), m.getBody(),
                m.getConversationId(), m.getInternetMessageId(), m.getReceivedAt());
    }
}
