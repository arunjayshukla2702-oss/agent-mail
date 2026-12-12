package com.bank.mail.rag;

import com.bank.mail.rag.embedding.EmbeddingGateway;
import com.bank.mail.rag.embedding.HashingEmbeddingGateway;
import com.bank.mail.rag.embedding.Vectors;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HashingEmbeddingGatewayTest {

    private final HashingEmbeddingGateway embedder = new HashingEmbeddingGateway();

    @Test
    void producesFixedDimensionNormalisedVector() {
        float[] v = embedder.embed("my card was blocked");
        assertThat(v).hasSize(EmbeddingGateway.DIMENSIONS);
        double norm = 0;
        for (float f : v) {
            norm += (double) f * f;
        }
        assertThat(Math.sqrt(norm)).isCloseTo(1.0, org.assertj.core.data.Offset.offset(1e-4));
    }

    @Test
    void isDeterministic() {
        assertThat(embedder.embed("reward points balance")).isEqualTo(embedder.embed("reward points balance"));
    }

    @Test
    void similarTextIsCloserThanUnrelated() {
        float[] a = embedder.embed("credit card was stolen please block");
        float[] b = embedder.embed("credit card was stolen please block it now");
        float[] c = embedder.embed("reward points redemption catalogue");
        assertThat(cosine(a, b)).isGreaterThan(cosine(a, c));
    }

    @Test
    void formatsVectorLiteral() {
        assertThat(Vectors.toLiteral(new float[] {0.5f, 0.25f})).isEqualTo("[0.5,0.25]");
    }

    private double cosine(float[] x, float[] y) {
        double dot = 0;
        for (int i = 0; i < x.length; i++) {
            dot += (double) x[i] * y[i];
        }
        return dot;   // both are unit vectors
    }
}
