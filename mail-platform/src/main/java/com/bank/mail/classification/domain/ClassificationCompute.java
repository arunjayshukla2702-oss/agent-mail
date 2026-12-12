package com.bank.mail.classification.domain;

import com.bank.mail.tracker.domain.GenerationRecord;

/**
 * Pure-compute classification result (§B fix): the parsed {@link ClassificationResult}
 * plus the (unsaved) {@code generation_record}. The LLM call that produced this ran
 * OUTSIDE any DB transaction; the caller persists {@code record} inside the single
 * commit that also creates the ticket, so a transient LLM failure leaves nothing
 * behind and the mail is retried cleanly.
 */
public record ClassificationCompute(ClassificationResult result, GenerationRecord record) { }
