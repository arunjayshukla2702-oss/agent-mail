package com.bank.mail.llm.gateway;

import java.util.List;

/**
 * Provider-agnostic LLM request. {@code purpose} lets a gateway (and the stub)
 * tailor behaviour: CLASSIFY, DRAFT, REFORMAT.
 */
public record GenerationRequest(
        String purpose,
        List<ChatMessage> messages,
        Integer maxTokens,
        Double temperature) {

    public String lastUserContent() {
        for (int i = messages.size() - 1; i >= 0; i--) {
            if ("user".equals(messages.get(i).role())) {
                return messages.get(i).content();
            }
        }
        return messages.isEmpty() ? "" : messages.get(messages.size() - 1).content();
    }
}
