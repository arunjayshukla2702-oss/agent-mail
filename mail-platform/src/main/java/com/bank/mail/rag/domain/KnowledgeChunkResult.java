package com.bank.mail.rag.domain;

/** A retrieved knowledge chunk with its relevance score. */
public record KnowledgeChunkResult(String content, String source, String sourceRef, double score) { }
