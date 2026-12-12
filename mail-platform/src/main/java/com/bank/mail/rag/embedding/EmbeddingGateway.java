package com.bank.mail.rag.embedding;

/**
 * Text → dense vector (§7.3). Default impl is a deterministic offline embedder so
 * dense pgvector retrieval works with no model; the real BGE-M3 impl (self-hosted,
 * 1024-dim, multilingual) swaps in behind a profile.
 */
public interface EmbeddingGateway {

    int DIMENSIONS = 1024;

    float[] embed(String text);

    String modelName();
}
