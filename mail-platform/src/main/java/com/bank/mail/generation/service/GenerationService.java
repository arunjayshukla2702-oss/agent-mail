package com.bank.mail.generation.service;

import com.bank.mail.banking.tools.CardBankingService;
import com.bank.mail.generation.domain.DraftCompute;
import com.bank.mail.generation.domain.DraftContext;
import com.bank.mail.generation.domain.GenerationOutcome;
import com.bank.mail.generation.domain.PromptTemplate;
import com.bank.mail.generation.repository.PromptTemplateRepository;
import com.bank.mail.llm.advisors.DraftReview;
import com.bank.mail.llm.advisors.OutputAdvisorChain;
import com.bank.mail.llm.gateway.ChatMessage;
import com.bank.mail.llm.gateway.GenerationRequest;
import com.bank.mail.llm.gateway.GenerationResult;
import com.bank.mail.llm.gateway.LlmGateway;
import com.bank.mail.rag.domain.KnowledgeChunkResult;
import com.bank.mail.rag.service.RagService;
import com.bank.mail.shared.util.Hashing;
import com.bank.mail.ticket.domain.Direction;
import com.bank.mail.ticket.domain.SenderType;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketMessage;
import com.bank.mail.ticket.repository.TicketMessageRepository;
import com.bank.mail.tracker.domain.GenerationRecord;
import com.bank.mail.tracker.repository.GenerationRecordRepository;
import com.bank.mail.tracker.service.IncidentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Prompt assembly + LLM draft (§7, §20.1 #7). The LLM call is a pure compute that
 * runs OUTSIDE any DB transaction ({@link #computeDraft}); persistence of the
 * {@code generation_record} and the AI-draft message happens in the caller's commit
 * ({@link #persistDraft}). This keeps external I/O out of the transaction (§B fix).
 */
@Service
public class GenerationService {

    private static final String DEFAULT_TEMPLATE_ID = "tpl-default-v1";

    private final LlmGateway llm;
    private final RagService rag;
    private final CardBankingService banking;
    private final OutputAdvisorChain advisors;
    private final PromptTemplateRepository templateRepo;
    private final GenerationRecordRepository generationRepo;
    private final TicketMessageRepository messageRepo;
    private final IncidentService incidentService;
    private final ObjectMapper mapper;

    public GenerationService(LlmGateway llm, RagService rag, CardBankingService banking,
                             OutputAdvisorChain advisors, PromptTemplateRepository templateRepo,
                             GenerationRecordRepository generationRepo, TicketMessageRepository messageRepo,
                             IncidentService incidentService, ObjectMapper mapper) {
        this.llm = llm;
        this.rag = rag;
        this.banking = banking;
        this.advisors = advisors;
        this.templateRepo = templateRepo;
        this.generationRepo = generationRepo;
        this.messageRepo = messageRepo;
        this.incidentService = incidentService;
        this.mapper = mapper;
    }

    /** Compute a draft reply — LLM call, NO persistence, NO transaction. */
    public DraftCompute computeDraft(DraftContext ctx, String maskedCustomerMessage) {
        return compute(ctx, maskedCustomerMessage, "DRAFT", maskedCustomerMessage);
    }

    private DraftCompute compute(DraftContext ctx, String userContent, String purpose, String ragQuery) {
        PromptTemplate template = resolveTemplate(ctx.categoryCode());
        List<KnowledgeChunkResult> chunks = rag.retrieve(ragQuery, ctx.categoryCode(), 3);
        List<String> chunkContents = chunks.stream().map(KnowledgeChunkResult::content).toList();

        Map<String, Object> liveData = buildLiveData(ctx);
        String userPrompt = render(template.getUserTemplate(), ctx, userContent, chunkContents, liveData);

        List<ChatMessage> messages = List.of(
                ChatMessage.system(template.getSystemPrompt()),
                ChatMessage.user(userPrompt));
        GenerationRequest request = new GenerationRequest(purpose, messages, 1024, 0.3);
        GenerationResult result = llm.generate(request);

        String draft = result.text();
        double classConfidence = ctx.confidence() == null ? 0.7 : ctx.confidence();
        DraftReview review = advisors.review(draft, chunkContents, ctx.sentiment(), classConfidence);

        GenerationRecord record = buildRecord(template, request, result, chunks, liveData, review);
        return new DraftCompute(draft, review, record);
    }

    /** Persist a computed draft (record + AI-draft message + incidents) in the caller's commit. */
    public GenerationOutcome persistDraft(Ticket ticket, DraftCompute dc) {
        dc.record().setTicketId(ticket.getId());
        GenerationRecord record = generationRepo.save(dc.record());

        if (!dc.review().piiSafe()) {
            incidentService.raise(ticket.getId(), "pii_leak", "high", "auto_scan",
                    "PiiLeakAdvisor blocked an AI draft before display.");
        } else if (!dc.review().accept()) {
            incidentService.raise(ticket.getId(), "hallucination", "medium", "auto_scan",
                    "GroundingAdvisor rejected an AI draft (unsupported claim).");
        }

        TicketMessage message = persistDraftMessage(ticket, dc.text());
        DraftReview r = dc.review();
        return new GenerationOutcome(message.getId(), record.getId(), dc.text(), r.accept(),
                r.confidence(), r.piiSafe(), r.groundingScore(), r.toneMatch());
    }

    /** Resolution Prompt Box (§20.5) — operates on an existing ticket; compute then persist. */
    public GenerationOutcome generateFromResolution(Ticket ticket, String resolutionText) {
        DraftCompute dc = compute(DraftContext.from(ticket), resolutionText, "REFORMAT", resolutionText);
        return persistDraft(ticket, dc);
    }

    private PromptTemplate resolveTemplate(String categoryCode) {
        return templateRepo.findFirstByCategoryCodeAndActiveTrueOrderByCreatedAtDesc(categoryCode)
                .or(() -> templateRepo.findFirstByCategoryCodeAndActiveTrueOrderByCreatedAtDesc("*"))
                .or(() -> templateRepo.findById(DEFAULT_TEMPLATE_ID))
                .orElseThrow(() -> new IllegalStateException("No active prompt template and no default present"));
    }

    private Map<String, Object> buildLiveData(DraftContext ctx) {
        String last4 = ctx.entities() == null ? null : Objects.toString(ctx.entities().get("card_last4"), null);
        return Map.of(
                "card_status", banking.getCardStatus(last4),
                "limit", banking.getCreditLimit(last4));
    }

    private String render(String tpl, DraftContext ctx, String message, List<String> chunks, Map<String, Object> liveData) {
        String retrieved = chunks.isEmpty() ? "(no specific knowledge found)" : String.join("\n- ", chunks);
        String live;
        try {
            live = mapper.writeValueAsString(liveData);
        } catch (Exception e) {
            live = "{}";
        }
        return tpl
                .replace("{{customer_message}}", nullSafe(message))
                .replace("{{category}}", nullSafe(ctx.categoryCode()))
                .replace("{{sub_category}}", nullSafe(ctx.subCategoryCode()))
                .replace("{{priority}}", ctx.priority() == null ? "" : ctx.priority().name())
                .replace("{{retrieved}}", "- " + retrieved)
                .replace("{{live_data}}", live);
    }

    private GenerationRecord buildRecord(PromptTemplate template, GenerationRequest request,
                                         GenerationResult result, List<KnowledgeChunkResult> chunks,
                                         Map<String, Object> liveData, DraftReview review) {
        GenerationRecord record = new GenerationRecord();
        record.setPurpose(request.purpose());
        record.setPromptTemplateId(template.getId());
        record.setPromptTemplateVersion(template.getVersion());
        record.setPromptHash(Hashing.sha256(template.getSystemPrompt() + "\n" + request.lastUserContent()));
        record.setRetrievalChunks(Map.of("chunks", chunks));
        record.setLiveDataSnapshot(liveData);
        record.setLlmRequestRedacted(Map.of("purpose", request.purpose(), "user", request.lastUserContent()));
        record.setLlmResponse(Map.of("text", result.text()));
        record.setConfidence(BigDecimal.valueOf(review.confidence()));
        record.setGroundingScore(BigDecimal.valueOf(review.groundingScore()));
        record.setPiiSafe(review.piiSafe());
        record.setToneMatch(review.toneMatch());
        record.setTokenInput(result.inputTokens());
        record.setTokenOutput(result.outputTokens());
        record.setCostInr(result.costInr());
        record.setLlmProvider(result.provider());
        record.setLlmModel(result.model());
        record.setGenerationLatencyMs((int) result.latencyMs());
        return record;
    }

    private TicketMessage persistDraftMessage(Ticket ticket, String draft) {
        TicketMessage message = new TicketMessage();
        message.setTicketId(ticket.getId());
        message.setDirection(Direction.OUTBOUND);
        message.setSenderType(SenderType.AI);
        message.setBodyRedacted(draft);
        message.setBodyHash(Hashing.sha256(draft));
        message.setAiDraft(true);
        return messageRepo.save(message);
    }

    private String nullSafe(String s) {
        return s == null ? "" : s;
    }
}
