package com.bank.mail.feedback.service;

import com.bank.mail.feedback.domain.TrainingExample;
import com.bank.mail.feedback.repository.TrainingExampleRepository;
import com.bank.mail.rag.embedding.EmbeddingGateway;
import com.bank.mail.rag.embedding.Vectors;
import com.bank.mail.shared.security.CurrentUserService;
import com.bank.mail.ticket.domain.Direction;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketMessage;
import com.bank.mail.ticket.repository.TicketMessageRepository;
import com.bank.mail.ticket.repository.TicketRepository;
import com.bank.mail.tracker.domain.FeedbackRecord;
import com.bank.mail.tracker.repository.FeedbackRecordRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * The weekly self-learning cycle (§14.2). Promotes unused agent-edit feedback into
 * approved {@code training_example}s, AND — this is how the RAG gets smarter over
 * time — publishes each approved resolution back into {@code knowledge_chunk} as a
 * {@code prior_ticket} document with an embedding. The next similar customer email
 * retrieves the agent-approved resolution as grounding context.
 *
 * <p>Runs every Monday 02:00 and can be triggered on demand from the UI.
 */
@Service
public class SelfLearningService {

    private static final Logger log = LoggerFactory.getLogger(SelfLearningService.class);

    private final FeedbackRecordRepository feedbackRepo;
    private final TrainingExampleRepository trainingRepo;
    private final TicketRepository ticketRepo;
    private final TicketMessageRepository messageRepo;
    private final NamedParameterJdbcTemplate jdbc;
    private final EmbeddingGateway embedder;

    public SelfLearningService(FeedbackRecordRepository feedbackRepo, TrainingExampleRepository trainingRepo,
                               TicketRepository ticketRepo, TicketMessageRepository messageRepo,
                               NamedParameterJdbcTemplate jdbc, EmbeddingGateway embedder) {
        this.feedbackRepo = feedbackRepo;
        this.trainingRepo = trainingRepo;
        this.ticketRepo = ticketRepo;
        this.messageRepo = messageRepo;
        this.jdbc = jdbc;
        this.embedder = embedder;
    }

    /** Weekly cycle (§14.2): Monday 02:00. */
    @Scheduled(cron = "0 0 2 * * MON")
    public void weeklyCycle() {
        int promoted = promoteAgentEdits();
        log.info("Weekly self-learning cycle promoted {} training example(s)", promoted);
    }

    /** Promote all unused, changed agent edits to training examples. @return count promoted. */
    @Transactional
    public int promoteAgentEdits() {
        List<FeedbackRecord> unused = feedbackRepo.findByUsedInTrainingAtIsNull();
        int promoted = 0;
        for (FeedbackRecord fb : unused) {
            if (!"agent_edit".equals(fb.getSource()) || fb.getTicketId() == null) {
                continue;
            }
            Map<String, Object> signal = fb.getSignalValue();
            boolean changed = signal != null && Boolean.TRUE.equals(signal.get("changed"));
            String edited = signal == null ? null : (String) signal.get("edited_body");
            if (!changed || edited == null || trainingRepo.existsBySourceFeedbackId(fb.getId())) {
                fb.setUsedInTrainingAt(Instant.now());
                feedbackRepo.save(fb);
                continue;
            }
            Ticket ticket = ticketRepo.findById(fb.getTicketId()).orElse(null);
            if (ticket == null) {
                continue;
            }
            TrainingExample example = new TrainingExample();
            example.setCategoryCode(ticket.getCategoryCode());
            example.setSubCategoryCode(ticket.getSubCategoryCode());
            example.setLanguage(ticket.getLanguage());
            example.setInputRedacted(firstInboundBody(ticket));
            example.setExpectedOutput(edited);
            example.setQualityScore(4);
            example.setSourceFeedbackId(fb.getId());
            example.setApprovedForTrainingAt(Instant.now());
            example.setApprovedBy(CurrentUserService.SYSTEM_ACTOR);
            trainingRepo.save(example);

            publishToKnowledge(example);

            fb.setUsedInTrainingAt(Instant.now());
            feedbackRepo.save(fb);
            promoted++;
        }
        return promoted;
    }

    /**
     * Feed the approved resolution back into the RAG corpus (§14 → §7.3). The chunk
     * pairs the masked customer issue with the agent-approved reply, so future
     * retrieval grounds new drafts in what a human actually approved.
     */
    private void publishToKnowledge(TrainingExample example) {
        String content = "Prior resolved case (" + String.valueOf(example.getCategoryCode()) + "). "
                + "Customer issue: " + trim(example.getInputRedacted(), 400)
                + " Approved resolution: " + trim(example.getExpectedOutput(), 600);
        jdbc.update("""
                INSERT INTO knowledge_chunk (content, embedding, embedding_model, category_code, language, source, source_ref)
                VALUES (:content, CAST(:vec AS vector), :model, :cat, :lang, 'prior_ticket', :ref)
                """,
                new MapSqlParameterSource()
                        .addValue("content", content)
                        .addValue("vec", Vectors.toLiteral(embedder.embed(content)))
                        .addValue("model", embedder.modelName())
                        .addValue("cat", example.getCategoryCode())
                        .addValue("lang", example.getLanguage() == null ? "en" : example.getLanguage())
                        .addValue("ref", "training/" + example.getId()));
        log.info("Published training example {} into RAG corpus ({})", example.getId(), example.getCategoryCode());
    }

    private String trim(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }

    @Transactional(readOnly = true)
    public List<TrainingExample> examples() {
        return trainingRepo.findTop500ByOrderByCreatedAtDesc();
    }

    private String firstInboundBody(Ticket ticket) {
        return messageRepo.findByTicketIdOrderByCreatedAtAsc(ticket.getId()).stream()
                .filter(m -> m.getDirection() == Direction.INBOUND)
                .map(TicketMessage::getBodyRedacted)
                .findFirst()
                .orElse("");
    }
}
