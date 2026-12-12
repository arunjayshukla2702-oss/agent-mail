package com.bank.mail.llm.gateway;

import com.bank.mail.shared.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;

/**
 * DeepSeek gateway — activated with {@code app.llm.provider=deepseek} and a
 * {@code DEEPSEEK_API_KEY}. Speaks the OpenAI-compatible Chat Completions API at
 * {@code app.llm.deepseek-base-url} (default https://api.deepseek.com), model
 * {@code app.llm.deepseek-model} (default deepseek-chat).
 *
 * <p><b>Degradation ladder (§15.3):</b> if the key is missing or the API call
 * fails, this gateway falls back to the deterministic keyword engine (same logic
 * as {@link StubLlmGateway}) so the pipeline never stalls — the draft is then
 * template-quality and flagged by lower confidence, not absent.
 *
 * <p><b>Compliance note (§7.0/§16):</b> DeepSeek has no ZDR contract and is not an
 * India-localized processor. It is suitable for dev/UAT with masked data only;
 * production for a regulated bank should run a ZDR-contracted provider or the
 * on-prem {@code local} profile (Qwen via vLLM). PII is masked before any call
 * regardless of provider.
 */
@Service
@ConditionalOnProperty(name = "app.llm.provider", havingValue = "deepseek")
public class DeepSeekLlmGateway implements LlmGateway {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekLlmGateway.class);

    // Indicative pricing (USD per 1M tokens, deepseek-chat) → INR.
    private static final BigDecimal USD_TO_INR = new BigDecimal("83");
    private static final BigDecimal IN_USD_PER_MTok = new BigDecimal("0.27");
    private static final BigDecimal OUT_USD_PER_MTok = new BigDecimal("1.10");

    private final AppProperties props;
    private final ObjectMapper mapper;
    private final RestClient http;
    private final StubLlmGateway fallback;

    public DeepSeekLlmGateway(AppProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
        this.fallback = new StubLlmGateway(mapper);
        this.http = RestClient.builder()
                .baseUrl(props.getLlm().getDeepseekBaseUrl())
                .requestFactory(clientFactory())
                .build();
        if (props.getLlm().getDeepseekApiKey().isBlank()) {
            log.warn("DEEPSEEK_API_KEY is empty — provider=deepseek calls will {} until a key is supplied.",
                    props.getLlm().isFallbackToStub()
                            ? "degrade to the deterministic engine"
                            : "fail and be retried (fallback disabled)");
        }
    }

    @Override
    public String providerName() {
        return "deepseek";
    }

    /**
     * §C fix: every DeepSeek call is guarded by a Resilience4j retry + circuit
     * breaker (instance {@code llm}). Transient failures retry with backoff; a run
     * of failures opens the breaker and {@link #onLlmDown} fast-fails to the
     * degradation decision instead of hammering a dead endpoint.
     */
    @Override
    @Retry(name = "llm")
    @CircuitBreaker(name = "llm", fallbackMethod = "onLlmDown")
    public GenerationResult generate(GenerationRequest request) {
        if (props.getLlm().getDeepseekApiKey().isBlank()) {
            return degraded(request, "no API key configured", null);
        }
        long start = System.nanoTime();
        JsonNode response = http.post()
                .uri("/chat/completions")
                .header("Authorization", "Bearer " + props.getLlm().getDeepseekApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(buildBody(request).toString())
                .retrieve()
                .body(JsonNode.class);

        long latency = (System.nanoTime() - start) / 1_000_000;
        String text = response == null ? ""
                : response.path("choices").path(0).path("message").path("content").asText("");
        if (text.isBlank()) {
            return degraded(request, "empty response", null);
        }
        int inTok = response.path("usage").path("prompt_tokens").asInt(0);
        int outTok = response.path("usage").path("completion_tokens").asInt(0);
        return new GenerationResult(text, "deepseek", props.getLlm().getDeepseekModel(),
                inTok, outTok, costInr(inTok, outTok), latency);
    }

    /** Circuit-breaker / post-retry fallback → the §15.3 degradation decision. */
    @SuppressWarnings("unused")
    private GenerationResult onLlmDown(GenerationRequest request, Throwable t) {
        if (t instanceof LlmUnavailableException llm) {
            throw llm;
        }
        return degraded(request, t.getMessage(), t instanceof Exception e ? e : new RuntimeException(t));
    }

    private ObjectNode buildBody(GenerationRequest request) {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", props.getLlm().getDeepseekModel());
        body.put("stream", false);
        body.put("max_tokens", request.maxTokens() != null ? request.maxTokens()
                : props.getLlm().getMaxOutputTokens());
        if (request.temperature() != null) {
            body.put("temperature", request.temperature());
        }
        // Classification must come back as strict JSON (§3.3).
        if ("CLASSIFY".equals(request.purpose())) {
            body.putObject("response_format").put("type", "json_object");
        }
        ArrayNode messages = body.putArray("messages");
        for (ChatMessage m : request.messages()) {
            ObjectNode msg = messages.addObject();
            msg.put("role", m.role());
            msg.put("content", m.content());
        }
        return body;
    }

    /**
     * Failure path. With {@code app.llm.fallback-to-stub=false} (default) this
     * throws — the caller's transaction rolls back and the mail is retried on the
     * next poll (§15.1 #1). With the flag on, the deterministic engine answers and
     * the degradation is tagged in the audit trail.
     */
    private GenerationResult degraded(GenerationRequest request, String reason, Exception cause) {
        if (!props.getLlm().isFallbackToStub()) {
            log.error("DeepSeek call failed ({}); fallback disabled — mail will be retried. purpose={}",
                    reason, request.purpose());
            throw new LlmUnavailableException("DeepSeek unavailable: " + reason, cause);
        }
        log.warn("DeepSeek call degraded to fallback engine ({}): purpose={}", reason, request.purpose());
        GenerationResult stub = fallback.generate(request);
        return new GenerationResult(stub.text(), "deepseek-fallback", "keyword-engine-v1",
                stub.inputTokens(), stub.outputTokens(), BigDecimal.ZERO, stub.latencyMs());
    }

    private org.springframework.http.client.ClientHttpRequestFactory clientFactory() {
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(10));
        factory.setReadTimeout(Duration.ofSeconds(60));
        return factory;
    }

    private BigDecimal costInr(int inTok, int outTok) {
        BigDecimal million = new BigDecimal("1000000");
        BigDecimal in = IN_USD_PER_MTok.multiply(BigDecimal.valueOf(inTok)).divide(million, 8, RoundingMode.HALF_UP);
        BigDecimal out = OUT_USD_PER_MTok.multiply(BigDecimal.valueOf(outTok)).divide(million, 8, RoundingMode.HALF_UP);
        return in.add(out).multiply(USD_TO_INR).setScale(4, RoundingMode.HALF_UP);
    }
}
