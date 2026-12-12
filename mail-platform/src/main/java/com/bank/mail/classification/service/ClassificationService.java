package com.bank.mail.classification.service;

import com.bank.mail.classification.domain.ClassificationCompute;
import com.bank.mail.classification.domain.ClassificationResult;
import com.bank.mail.i18n.detector.LanguageDetector;
import com.bank.mail.llm.gateway.ChatMessage;
import com.bank.mail.llm.gateway.GenerationRequest;
import com.bank.mail.llm.gateway.GenerationResult;
import com.bank.mail.llm.gateway.LlmGateway;
import com.bank.mail.ticket.domain.Priority;
import com.bank.mail.tracker.domain.GenerationRecord;
import com.bank.mail.tracker.repository.GenerationRecordRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Classifies an inbound (already PII-masked) message into the 32-category taxonomy
 * (§3) using the {@link LlmGateway}, merges a script-based language detection
 * (§13.1) and pre-extracted entities, and persists a {@code generation_record}
 * for audit/training (§8.2).
 */
@Service
public class ClassificationService {

    private static final Logger log = LoggerFactory.getLogger(ClassificationService.class);

    private static final String SYSTEM = """
            You are a credit-card email classifier for Punjab National Bank.
            Respond with ONLY a JSON object with keys:
            category_code, sub_category_code, priority (CRITICAL|HIGH|MEDIUM|LOW), sentiment,
            confidence (0..1), entities (object), suggested_action, reasoning.
            category_code MUST be exactly one of:
            """ + String.join(", ", com.bank.mail.classification.domain.Taxonomy.CODES) + """
            \nIf none fits, use OTHER_UNCLASSIFIED. The input is already PII-masked.
            """;

    private final LlmGateway llm;
    private final ObjectMapper mapper;
    private final LanguageDetector languageDetector;
    private final GenerationRecordRepository generationRepo;

    public ClassificationService(LlmGateway llm, ObjectMapper mapper,
                                 LanguageDetector languageDetector,
                                 GenerationRecordRepository generationRepo) {
        this.llm = llm;
        this.mapper = mapper;
        this.languageDetector = languageDetector;
        this.generationRepo = generationRepo;
    }

    /**
     * Classify the (already masked) message via the LLM — NO persistence, NO DB
     * transaction. Returns the parsed result and an unsaved {@code generation_record}
     * for the caller to persist inside the single ticket-creation commit (§B fix).
     */
    public ClassificationCompute compute(String maskedBody, Map<String, Object> seedEntities) {
        List<ChatMessage> messages = List.of(
                ChatMessage.system(SYSTEM),
                ChatMessage.user(maskedBody));
        GenerationRequest request = new GenerationRequest("CLASSIFY", messages, 512, 0.0);
        GenerationResult result = llm.generate(request);

        String language = languageDetector.detect(maskedBody);
        Parsed parsed = parse(result.text());

        Map<String, Object> entities = new HashMap<>();
        if (parsed.entities != null) {
            entities.putAll(parsed.entities);
        }
        if (seedEntities != null) {
            seedEntities.forEach((k, v) -> { if (v != null) entities.put(k, v); });
        }

        GenerationRecord record = new GenerationRecord();
        record.setPurpose("CLASSIFY");
        record.setLlmProvider(result.provider());
        record.setLlmModel(result.model());
        record.setTokenInput(result.inputTokens());
        record.setTokenOutput(result.outputTokens());
        record.setCostInr(result.costInr());
        record.setGenerationLatencyMs((int) result.latencyMs());
        record.setConfidence(BigDecimal.valueOf(parsed.confidence));
        record.setPiiSafe(true);  // input was masked before this call (§16.1)
        record.setLlmRequestRedacted(Map.of("purpose", "CLASSIFY", "input", maskedBody));
        record.setLlmResponse(Map.of("text", result.text()));

        ClassificationResult resultDto = new ClassificationResult(parsed.category, parsed.subCategory,
                parsed.priority, language, parsed.sentiment, parsed.confidence, entities,
                parsed.suggestedAction, parsed.reasoning, null);
        return new ClassificationCompute(resultDto, record);
    }

    /** Persist the classification generation_record inside the caller's commit. */
    public GenerationRecord persist(UUID ticketId, GenerationRecord record) {
        record.setTicketId(ticketId);
        return generationRepo.save(record);
    }

    private Parsed parse(String json) {
        Parsed p = new Parsed();
        try {
            JsonNode node = mapper.readTree(json);
            // Validate/repair the label: a real LLM can drift off-taxonomy (§3.1),
            // and an invalid code would poison RAG filtering + policy lookups.
            p.category = com.bank.mail.classification.domain.Taxonomy
                    .normalise(text(node, "category_code", "OTHER_UNCLASSIFIED"));
            p.subCategory = node.hasNonNull("sub_category_code") ? node.get("sub_category_code").asText() : null;
            p.priority = priority(text(node, "priority", "MEDIUM"));
            p.sentiment = text(node, "sentiment", "neutral");
            p.confidence = node.path("confidence").asDouble(0.5);
            p.suggestedAction = text(node, "suggested_action", null);
            p.reasoning = text(node, "reasoning", null);
            if (node.has("entities") && node.get("entities").isObject()) {
                p.entities = mapper.convertValue(node.get("entities"), Map.class);
            }
        } catch (Exception e) {
            log.warn("Classifier returned non-JSON output; defaulting to OTHER_UNCLASSIFIED: {}", e.getMessage());
            p.category = "OTHER_UNCLASSIFIED";
            p.priority = Priority.LOW;
            p.sentiment = "neutral";
            p.confidence = 0.4;
        }
        return p;
    }

    private String text(JsonNode node, String field, String dflt) {
        return node.hasNonNull(field) ? node.get(field).asText() : dflt;
    }

    private Priority priority(String value) {
        try {
            return Priority.valueOf(value.toUpperCase());
        } catch (Exception e) {
            return Priority.MEDIUM;
        }
    }

    private static final class Parsed {
        String category = "OTHER_UNCLASSIFIED";
        String subCategory;
        Priority priority = Priority.MEDIUM;
        String sentiment = "neutral";
        double confidence = 0.5;
        String suggestedAction;
        String reasoning;
        @SuppressWarnings("unchecked")
        Map<String, Object> entities;
    }
}
