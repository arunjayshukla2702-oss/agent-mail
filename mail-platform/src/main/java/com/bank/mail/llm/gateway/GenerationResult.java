package com.bank.mail.llm.gateway;

import java.math.BigDecimal;

/** Provider-agnostic LLM response with cost/latency telemetry for the audit log. */
public record GenerationResult(
        String text,
        String provider,
        String model,
        int inputTokens,
        int outputTokens,
        BigDecimal costInr,
        long latencyMs) {
}
