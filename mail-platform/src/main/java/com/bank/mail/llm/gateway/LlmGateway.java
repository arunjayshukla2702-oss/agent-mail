package com.bank.mail.llm.gateway;

/**
 * The single inference boundary (§7.2). Implementations: {@code StubLlmGateway}
 * (default, deterministic, no network), {@code ClaudeLlmGateway} (Anthropic ZDR).
 *
 * <p>Cross-cutting concerns (PII redaction, output validation, retry, cost
 * recording, generation-record persistence) are applied by callers / advisors —
 * see {@code generation} and {@code classification} modules.
 */
public interface LlmGateway {

    GenerationResult generate(GenerationRequest request);

    /** Name of the active provider for telemetry: stub | claude | haiku | local. */
    String providerName();
}
