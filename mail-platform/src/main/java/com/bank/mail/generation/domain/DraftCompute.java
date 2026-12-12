package com.bank.mail.generation.domain;

import com.bank.mail.llm.advisors.DraftReview;
import com.bank.mail.tracker.domain.GenerationRecord;

/**
 * Pure-compute draft (§B fix): the generated text, the advisor verdict, and the
 * unsaved {@code generation_record}. Produced by an LLM call that ran OUTSIDE any
 * DB transaction; the caller persists it in the ticket-creation commit.
 */
public record DraftCompute(String text, DraftReview review, GenerationRecord record) { }
