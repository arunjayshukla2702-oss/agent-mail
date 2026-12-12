package com.bank.mail.ingestion.service;

import com.bank.mail.classification.domain.ClassificationCompute;
import com.bank.mail.classification.service.ClassificationService;
import com.bank.mail.generation.domain.DraftCompute;
import com.bank.mail.generation.domain.DraftContext;
import com.bank.mail.generation.service.GenerationService;
import com.bank.mail.ingestion.domain.InboundEmail;
import com.bank.mail.ingestion.domain.IngestionResult;
import com.bank.mail.pii.masker.PiiMasker;
import com.bank.mail.shared.idempotency.IdempotencyService;
import com.bank.mail.shared.util.Hashing;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.service.ReopenEvaluator;
import com.bank.mail.ticket.service.TicketService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The inbound pipeline (§20.1), reworked for transactional correctness (§B fix):
 *
 * <ol>
 *   <li>dedup (released on failure so a transient error retries, not drops);</li>
 *   <li>PII mask;</li>
 *   <li>thread match;</li>
 *   <li><b>classify + draft — LLM calls OUTSIDE any DB transaction</b>;</li>
 *   <li>a single transactional commit ({@link IngestionCommitService}) that persists
 *       everything and <b>enqueues</b> the outbound send to the outbox.</li>
 * </ol>
 *
 * If any LLM call fails, nothing is persisted and the idempotency key is released,
 * so the mail stays unread and is retried — no silent loss, no partial/duplicate
 * ticket, and no customer email ever sent inside a transaction.
 */
@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final IdempotencyService idempotency;
    private final PiiMasker masker;
    private final TicketService ticketService;
    private final ClassificationService classificationService;
    private final GenerationService generationService;
    private final IngestionCommitService commit;

    public IngestionService(IdempotencyService idempotency, PiiMasker masker, TicketService ticketService,
                            ClassificationService classificationService, GenerationService generationService,
                            IngestionCommitService commit) {
        this.idempotency = idempotency;
        this.masker = masker;
        this.ticketService = ticketService;
        this.classificationService = classificationService;
        this.generationService = generationService;
        this.commit = commit;
    }

    public IngestionResult ingest(InboundEmail email) {
        String idemKey = "inbound:" + Hashing.sha256(email.idempotencyBasis());
        if (!idempotency.firstSeen(idemKey, Duration.ofDays(7))) {
            log.info("Duplicate inbound ignored: {}", email.internetMessageId());
            return IngestionResult.duplicateResult();
        }
        try {
            return process(email);
        } catch (RuntimeException e) {
            // §B fix / §15.1 #1: release the reservation so this mail is retried,
            // not silently dropped as a "duplicate" after a transient failure.
            idempotency.release(idemKey);
            throw e;
        }
    }

    private IngestionResult process(InboundEmail email) {
        // PII mask before anything is stored / sent to the LLM (§16.1)
        String maskedBody = masker.maskForLlm(email.subject() + "\n\n" + email.body());
        String maskedName = masker.maskName(email.fromName());
        String cardLast4 = masker.extractCardLast4(email.subject() + " " + email.body());

        Map<String, Object> seedEntities = new HashMap<>();
        if (cardLast4 != null) {
            seedEntities.put("card_last4", cardLast4);
        }

        Optional<Ticket> match = ticketService.latestThreadMatch(email.from(), email.conversationId());
        ReopenEvaluator.Decision decision = ticketService.reopenDecision(match.orElse(null));

        return switch (decision) {
            case APPEND -> {
                // LLM compute OUTSIDE the tx, then commit.
                DraftCompute dc = generationService.computeDraft(DraftContext.from(match.get()), maskedBody);
                yield commit.persistAppend(match.get(), maskedBody, dc);
            }
            case REOPEN -> {
                ClassificationCompute cc = classificationService.compute(maskedBody, seedEntities);
                DraftCompute dc = generationService.computeDraft(DraftContext.from(cc.result()), maskedBody);
                yield commit.persistReopen(match.get(), maskedBody, cc, dc);
            }
            case NEW -> {
                ClassificationCompute cc = classificationService.compute(maskedBody, seedEntities);
                DraftCompute dc = generationService.computeDraft(DraftContext.from(cc.result()), maskedBody);
                yield commit.persistNew(email, maskedBody, maskedName, cc, dc);
            }
        };
    }
}
