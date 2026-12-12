package com.bank.mail.llm.gateway;

/**
 * The configured real LLM could not produce a result and deterministic fallback is
 * disabled ({@code app.llm.fallback-to-stub=false}). Ingestion lets this propagate
 * so the mail stays unread and is retried on the next poll cycle (§15.1 #1 — no
 * silent failure, no deterministic drafts pretending to be the model).
 */
public class LlmUnavailableException extends RuntimeException {
    public LlmUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
