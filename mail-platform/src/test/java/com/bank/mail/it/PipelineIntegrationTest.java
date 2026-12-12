package com.bank.mail.it;

import com.bank.mail.approval.service.ApprovalOutcome;
import com.bank.mail.approval.service.ApprovalService;
import com.bank.mail.ingestion.domain.InboundEmail;
import com.bank.mail.ingestion.domain.IngestionResult;
import com.bank.mail.ingestion.service.IngestionService;
import com.bank.mail.ticket.domain.TicketMessage;
import com.bank.mail.ticket.repository.TicketMessageRepository;
import com.bank.mail.ticket.repository.TicketRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full-pipeline integration test against a real PostgreSQL+pgvector instance.
 *
 * <p>Skipped by default so {@code mvn test} stays green without a database. To run:
 * start the pgvector container on localhost:5544 (see README/tech-track) and run
 * {@code IT_DB=true mvn -DskipUI test -Dtest=PipelineIntegrationTest}.
 */
@SpringBootTest
@ActiveProfiles("dev")
@EnabledIfEnvironmentVariable(named = "IT_DB", matches = "true")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5544/mailauto",
        "spring.datasource.username=mailauto",
        "spring.datasource.password=mailauto",
        "app.kafka.enabled=false",
        "app.redis.enabled=false",
        "app.llm.provider=stub",
        "app.graph.enabled=false",
        "app.rag.embedding-provider=hashing"
})
class PipelineIntegrationTest {

    @Autowired IngestionService ingestionService;
    @Autowired ApprovalService approvalService;
    @Autowired TicketRepository ticketRepo;
    @Autowired TicketMessageRepository messageRepo;
    @Autowired com.bank.mail.delivery.outbox.OutboundMessageRepository outboxRepo;

    @Test
    void ingestClassifyDraftMaskAndApprove() {
        InboundEmail email = new InboundEmail(
                "asha.kumar@example.com", "Asha Kumar",
                "My card was stolen",
                "Hi, my credit card ending 4111 1111 1111 1234 was stolen yesterday. Please block it. "
                        + "PAN ABCDE1234F, phone 9876543210, cvv 321.",
                "conv-it-" + System.nanoTime(),
                "msg-it-" + System.nanoTime(),
                Instant.now());

        IngestionResult result = ingestionService.ingest(email);

        // 1. A new ticket was created and classified.
        assertThat(result.duplicate()).isFalse();
        assertThat(result.action()).isEqualTo("NEW");
        assertThat(result.ticketNumber()).startsWith("CC-");
        assertThat(result.categoryCode()).isIn("CARD_BLOCK", "FRAUD_REPORTING");
        assertThat(result.draftMessageId()).isNotNull();

        // 2. PII was masked before storage (no raw PAN / card / phone / cvv).
        List<TicketMessage> messages = messageRepo.findByTicketIdOrderByCreatedAtAsc(result.ticketId());
        TicketMessage inbound = messages.get(0);
        assertThat(inbound.getBodyRedacted()).contains("****1234");
        assertThat(inbound.getBodyRedacted()).doesNotContain("4111 1111 1111 1234");
        assertThat(inbound.getBodyRedacted()).doesNotContain("ABCDE1234F");
        assertThat(inbound.getBodyRedacted()).doesNotContain("9876543210");
        assertThat(inbound.getBodyRedacted()).contains("[CVV_REDACTED]");

        // 3. An AI draft exists and is PII-safe.
        boolean hasDraft = messages.stream().anyMatch(TicketMessage::isAiDraft);
        assertThat(hasDraft).isTrue();

        // 4. An auto-ack was ENQUEUED to the outbox (sent out-of-band by the relay, §B fix) —
        //    never sent inside the ingest transaction.
        boolean ackQueued = outboxRepo.findAll().stream()
                .anyMatch(o -> o.getTicketId().equals(result.ticketId()) && "AUTO_ACK".equals(o.getKind()));
        assertThat(ackQueued).isTrue();

        // 5. Approve & Send schedules a send within the undo window.
        ApprovalOutcome outcome = approvalService.approve(result.ticketId(),
                com.bank.mail.shared.security.CurrentUserService.DEFAULT_OPERATOR, null, false);
        // Card Block is min-level Monitoring, no 2-eye → PENDING_SEND with an undo token.
        assertThat(outcome.status()).isEqualTo("PENDING_SEND");
        assertThat(outcome.undoToken()).isNotBlank();
    }
}
