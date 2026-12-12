package com.bank.mail.llm.gateway;

import com.bank.mail.shared.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

/**
 * Self-hosted LLM gateway (§7.1 Phase 4) — activated with {@code app.llm.provider=local}.
 * Speaks the Ollama / vLLM OpenAI-compatible chat API on {@code app.llm.local-base-url}.
 * Cost is ₹0 (on-prem inference, full data sovereignty — no external API call).
 *
 * <p>Same {@link LlmGateway} contract as Stub/Claude, so the cutover is config-only.
 */
@Service
@ConditionalOnProperty(name = "app.llm.provider", havingValue = "local")
public class LocalLlmGateway implements LlmGateway {

    private final AppProperties props;
    private final ObjectMapper mapper;
    private final RestClient http;

    public LocalLlmGateway(AppProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
        this.http = RestClient.builder().baseUrl(props.getLlm().getLocalBaseUrl()).build();
    }

    @Override
    public String providerName() {
        return "local";
    }

    @Override
    public GenerationResult generate(GenerationRequest request) {
        long start = System.nanoTime();
        String model = props.getLlm().getPrimaryModel();

        ObjectNode body = mapper.createObjectNode();
        body.put("model", model);
        body.put("stream", false);
        ArrayNode messages = body.putArray("messages");
        for (ChatMessage m : request.messages()) {
            ObjectNode msg = messages.addObject();
            msg.put("role", m.role());
            msg.put("content", m.content());
        }

        JsonNode response = http.post()
                .uri("/api/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .body(body.toString())
                .retrieve()
                .body(JsonNode.class);

        long latency = (System.nanoTime() - start) / 1_000_000;
        String text = response == null ? "" : response.path("message").path("content").asText("");
        int inTok = response == null ? 0 : response.path("prompt_eval_count").asInt(0);
        int outTok = response == null ? 0 : response.path("eval_count").asInt(0);
        return new GenerationResult(text, "local", model, inTok, outTok, BigDecimal.ZERO, latency);
    }
}
