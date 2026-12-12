package com.bank.mail.llm.advisors;

/**
 * Outcome of one advisor (§7.6). {@code pass=false} means the draft must not be
 * sent as-is (block / redraft / human queue, depending on the advisor).
 */
public record AdvisorResult(String advisor, boolean pass, double score, String reason) { }
