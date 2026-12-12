package com.bank.mail.rag.embedding;

import com.bank.mail.shared.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Real self-hosted <b>BGE-M3</b> embeddings (§7.3) — 1024-dim, multilingual
 * (English + Indian languages), served by a Hugging Face Text-Embeddings-Inference
 * (TEI) / vLLM container at {@code app.rag.embedding-base-url}. This is the default
 * embedding provider; the deterministic hashing embedder is only used when
 * {@code app.rag.embedding-provider=hashing} (offline dev / unit tests).
 *
 * <p>Data-sovereignty: on-prem inference, no external API — safe for PII-adjacent
 * ticket text under RBI localization.
 */
@Component
@ConditionalOnProperty(name = "app.rag.embedding-provider", havingValue = "bge", matchIfMissing = true)
public class BgeEmbeddingGateway implements EmbeddingGateway {

    private static final Logger log = LoggerFactory.getLogger(BgeEmbeddingGateway.class);

    private final RestClient http;
    private final String model;
    private final int dim;
    private volatile boolean warnedDim = false;

    public BgeEmbeddingGateway(AppProperties props) {
        AppProperties.Rag rag = props.getRag();
        this.model = rag.getEmbeddingModel();
        this.dim = rag.getEmbeddingDim();
        this.http = RestClient.builder().baseUrl(rag.getEmbeddingBaseUrl()).build();
        log.info("BGE embeddings: model={} dim={} endpoint={}", model, dim, rag.getEmbeddingBaseUrl());
    }

    @Override
    public float[] embed(String text) {
        // TEI native endpoint: POST /embed {"inputs": "..."} -> [[float, ...]]
        JsonNode resp = http.post()
                .uri("/embed")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("inputs", text == null ? "" : text, "truncate", true))
                .retrieve()
                .body(JsonNode.class);
        if (resp == null || !resp.isArray() || resp.isEmpty() || !resp.get(0).isArray()) {
            throw new IllegalStateException("Unexpected embeddings response shape");
        }
        JsonNode vec = resp.get(0);
        if (dim > 0 && vec.size() != dim && !warnedDim) {
            // Column is dimension-flexible (V12); just note a config drift once.
            log.warn("Embedding dim {} differs from configured app.rag.embedding-dim {} — using actual", vec.size(), dim);
            warnedDim = true;
        }
        float[] out = new float[vec.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = (float) vec.get(i).asDouble();
        }
        return out;
    }

    @Override
    public String modelName() {
        return model;
    }
}
