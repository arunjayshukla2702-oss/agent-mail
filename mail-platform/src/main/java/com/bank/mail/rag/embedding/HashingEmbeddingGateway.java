package com.bank.mail.rag.embedding;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Deterministic, dependency-free embedder — used ONLY when
 * {@code app.rag.embedding-provider=hashing} (offline dev / unit tests). The real
 * deployment uses {@link BgeEmbeddingGateway} (BGE-M3). Hashes tokens into a fixed
 * 1024-dim, L2-normalised vector so the dense pgvector path still works with no
 * embedding server. Not semantically strong.
 */
@Component
@ConditionalOnProperty(name = "app.rag.embedding-provider", havingValue = "hashing")
public class HashingEmbeddingGateway implements EmbeddingGateway {

    @Override
    public float[] embed(String text) {
        float[] v = new float[DIMENSIONS];
        if (text == null || text.isBlank()) {
            v[0] = 1f;
            return v;
        }
        String[] tokens = text.toLowerCase().replaceAll("[^a-z0-9\\s]", " ").split("\\s+");
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            int h = token.hashCode();
            int idx = Math.floorMod(h, DIMENSIONS);
            v[idx] += 1f;
            // a second hashed feature adds a little cross-token signal
            int idx2 = Math.floorMod(h * 31 + 7, DIMENSIONS);
            v[idx2] += 0.5f;
        }
        return normalise(v);
    }

    @Override
    public String modelName() {
        return "hashing-stub-1024";
    }

    private float[] normalise(float[] v) {
        double sum = 0;
        for (float f : v) {
            sum += (double) f * f;
        }
        double norm = Math.sqrt(sum);
        if (norm == 0) {
            v[0] = 1f;
            return v;
        }
        for (int i = 0; i < v.length; i++) {
            v[i] = (float) (v[i] / norm);
        }
        return v;
    }
}
