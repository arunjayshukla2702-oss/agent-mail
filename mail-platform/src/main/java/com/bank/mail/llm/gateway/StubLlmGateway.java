package com.bank.mail.llm.gateway;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Deterministic, zero-credential LLM used by default (app.llm.provider=stub).
 * Lets the entire ingestion→classification→generation pipeline run and be tested
 * offline. Behaviour is driven by {@link GenerationRequest#purpose()}.
 */
@Service
@ConditionalOnProperty(name = "app.llm.provider", havingValue = "stub", matchIfMissing = true)
public class StubLlmGateway implements LlmGateway {

    private final ObjectMapper mapper;
    private final KeywordClassifier classifier = new KeywordClassifier();

    public StubLlmGateway(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public String providerName() {
        return "stub";
    }

    @Override
    public GenerationResult generate(GenerationRequest request) {
        long start = System.nanoTime();
        String text = switch (request.purpose() == null ? "DRAFT" : request.purpose()) {
            case "CLASSIFY" -> classifyJson(request.lastUserContent());
            case "REFORMAT" -> reformat(request.lastUserContent());
            default -> draft(request.lastUserContent());
        };
        long latency = (System.nanoTime() - start) / 1_000_000;
        int inTok = estimateTokens(request);
        int outTok = Math.max(1, text.length() / 4);
        return new GenerationResult(text, "stub", "stub-deterministic-v1", inTok, outTok,
                BigDecimal.ZERO, latency);
    }

    private String classifyJson(String message) {
        KeywordClassifier.Result r = classifier.classify(message);
        ObjectNode root = mapper.createObjectNode();
        root.put("category_code", r.category());
        root.putNull("sub_category_code");
        root.put("priority", r.priority());
        root.put("sentiment", r.sentiment());
        root.put("confidence", r.confidence());
        ObjectNode entities = root.putObject("entities");
        // card_last4 is extracted by the service via PiiMasker; left null here.
        entities.putNull("card_last4");
        entities.putNull("amount");
        entities.putNull("transaction_id");
        entities.putNull("date_mentioned");
        entities.putNull("merchant");
        root.put("suggested_action", r.suggestedAction());
        root.put("reasoning", r.reasoning());
        return root.toString();
    }

    private String draft(String prompt) {
        // Deterministic, PII-free reply, grounded in the top retrieved knowledge chunk
        // (parsed from the rendered prompt) so RAG's effect is visible even offline.
        String policy = firstRetrievedChunk(prompt);
        StringBuilder sb = new StringBuilder("Dear Customer,\n\n")
                .append("Thank you for reaching out to us. We have received your request and our team is ")
                .append("reviewing it with priority.");
        if (!policy.isBlank()) {
            sb.append("\n\nAs per PNB policy: ").append(policy);
        }
        sb.append("\n\nWe will update you with the next steps shortly. Rest assured, your card ")
          .append("security and satisfaction are important to us.\n\nWarm regards,\nPNB Card Services");
        return sb.toString();
    }

    private String reformat(String prompt) {
        // The rendered template carries the agent's root cause in the "Customer message:"
        // slot (§20.5); lift it out so the reply contains only the resolution.
        String resolution = extractCustomerMessage(prompt);
        return "Dear Customer,\n\n" + resolution + "\n\n"
                + "If you have any further questions, please reply to this email.\n\n"
                + "Warm regards,\nPNB Card Services";
    }

    private String extractCustomerMessage(String prompt) {
        if (prompt == null) {
            return "";
        }
        int start = prompt.indexOf("Customer message:");
        if (start < 0) {
            return prompt;
        }
        start += "Customer message:".length();
        int end = prompt.indexOf("Category:", start);
        String section = end > start ? prompt.substring(start, end) : prompt.substring(start);
        return section.trim();
    }

    /** Pull the first bullet under "Retrieved knowledge:" out of the rendered prompt. */
    private String firstRetrievedChunk(String prompt) {
        if (prompt == null) {
            return "";
        }
        int start = prompt.indexOf("Retrieved knowledge:");
        if (start < 0) {
            return "";
        }
        int end = prompt.indexOf("Live card data:", start);
        String section = end > start ? prompt.substring(start, end) : prompt.substring(start);
        for (String line : section.split("\n")) {
            String trimmed = line.trim();
            if (trimmed.startsWith("- ") && trimmed.length() > 10
                    && !trimmed.contains("no specific knowledge found")) {
                String chunk = trimmed.substring(2).trim();
                // keep it to roughly two sentences
                int cut = nthSentenceEnd(chunk, 2);
                return cut > 0 ? chunk.substring(0, cut) : chunk;
            }
        }
        return "";
    }

    private int nthSentenceEnd(String text, int n) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '.') {
                count++;
                if (count == n) {
                    return i + 1;
                }
            }
        }
        return -1;
    }

    private int estimateTokens(GenerationRequest request) {
        int chars = 0;
        for (ChatMessage m : request.messages()) {
            chars += m.content() == null ? 0 : m.content().length();
        }
        return Math.max(1, chars / 4);
    }
}
