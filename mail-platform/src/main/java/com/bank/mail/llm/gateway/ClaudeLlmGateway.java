package com.bank.mail.llm.gateway;

import com.bank.mail.shared.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Anthropic Claude gateway (§7) — activated with {@code app.llm.provider=claude}
 * and an {@code ANTHROPIC_API_KEY}. Uses the Messages API. Runs under the
 * organisation's <b>Zero-Data-Retention (ZDR) contract</b> (§7.0): prompts must
 * already be PII-masked before they arrive here.
 *
 * <p>The model id is configuration-driven ({@code app.llm.primary-model}); set it
 * to the latest available Claude Sonnet/Opus id for your account.
 */
@Service
@ConditionalOnProperty(name = "app.llm.provider", havingValue = "claude")
public class ClaudeLlmGateway implements LlmGateway {

    private static final Logger log = LoggerFactory.getLogger(ClaudeLlmGateway.class);
    private static final String ENDPOINT = "https://api.anthropic.com/v1/messages";
    private static final String ANTHROPIC_VERSION = "2023-06-01";

    // Indicative pricing (USD per 1M tokens) → INR. Override per contract if needed.
    private static final BigDecimal USD_TO_INR = new BigDecimal("83");
    private static final BigDecimal IN_USD_PER_MTok = new BigDecimal("3");
    private static final BigDecimal OUT_USD_PER_MTok = new BigDecimal("15");

    private final AppProperties props;
    private final ObjectMapper mapper;
    private final RestClient http;

    public ClaudeLlmGateway(AppProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
        this.http = RestClient.builder()
                .baseUrl(ENDPOINT)
                .defaultHeader("x-api-key", props.getLlm().getAnthropicApiKey())
                .defaultHeader("anthropic-version", ANTHROPIC_VERSION)
                .build();
    }

    @Override
    public String providerName() {
        return "claude";
    }

    @Override
    public GenerationResult generate(GenerationRequest request) {
        long start = System.nanoTime();
        String model = props.getLlm().getPrimaryModel();

        ObjectNode body = mapper.createObjectNode();
        body.put("model", model);
        body.put("max_tokens", request.maxTokens() != null ? request.maxTokens()
                : props.getLlm().getMaxOutputTokens());
        if (request.temperature() != null) {
            body.put("temperature", request.temperature());
        }

        StringBuilder system = new StringBuilder();
        ArrayNode messages = body.putArray("messages");
        for (ChatMessage m : request.messages()) {
            if ("system".equals(m.role())) {
                if (system.length() > 0) {
                    system.append("\n\n");
                }
                system.append(m.content());
            } else {
                ObjectNode msg = messages.addObject();
                msg.put("role", m.role());
                msg.put("content", m.content());
            }
        }
        if (system.length() > 0) {
            body.put("system", system.toString());
        }

        JsonNode response = http.post()
                .contentType(MediaType.APPLICATION_JSON)
                .body(body.toString())
                .retrieve()
                .body(JsonNode.class);

        long latency = (System.nanoTime() - start) / 1_000_000;
        String text = extractText(response);
        int inTok = response.path("usage").path("input_tokens").asInt(0);
        int outTok = response.path("usage").path("output_tokens").asInt(0);
        return new GenerationResult(text, "claude", model, inTok, outTok, costInr(inTok, outTok), latency);
    }

    private String extractText(JsonNode response) {
        JsonNode content = response.path("content");
        if (content.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode block : content) {
                if ("text".equals(block.path("type").asText())) {
                    sb.append(block.path("text").asText());
                }
            }
            return sb.toString();
        }
        log.warn("Unexpected Claude response shape: {}", response);
        return "";
    }

    private BigDecimal costInr(int inTok, int outTok) {
        BigDecimal million = new BigDecimal("1000000");
        BigDecimal in = IN_USD_PER_MTok.multiply(BigDecimal.valueOf(inTok)).divide(million, 8, RoundingMode.HALF_UP);
        BigDecimal out = OUT_USD_PER_MTok.multiply(BigDecimal.valueOf(outTok)).divide(million, 8, RoundingMode.HALF_UP);
        return in.add(out).multiply(USD_TO_INR).setScale(4, RoundingMode.HALF_UP);
    }
}
