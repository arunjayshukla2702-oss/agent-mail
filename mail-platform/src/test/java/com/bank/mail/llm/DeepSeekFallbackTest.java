package com.bank.mail.llm;

import com.bank.mail.llm.gateway.ChatMessage;
import com.bank.mail.llm.gateway.DeepSeekLlmGateway;
import com.bank.mail.llm.gateway.GenerationRequest;
import com.bank.mail.llm.gateway.GenerationResult;
import com.bank.mail.llm.gateway.LlmUnavailableException;
import com.bank.mail.shared.config.AppProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Failure semantics around DeepSeek (§15.3). Default policy is REAL LLM ONLY
 * ({@code fallback-to-stub=false}): a failed call throws so the mail is retried —
 * no deterministic draft ever masquerades as the model. The deterministic engine
 * only answers when ops explicitly enable the flag.
 */
class DeepSeekFallbackTest {

    private DeepSeekLlmGateway gateway(boolean fallbackToStub) {
        AppProperties props = new AppProperties();
        props.getLlm().setDeepseekApiKey("");   // no key → failure path
        props.getLlm().setFallbackToStub(fallbackToStub);
        return new DeepSeekLlmGateway(props, new ObjectMapper());
    }

    private GenerationRequest classifyRequest() {
        return new GenerationRequest("CLASSIFY",
                List.of(ChatMessage.system("classify"), ChatMessage.user("my card was stolen, please block it")),
                256, 0.0);
    }

    @Test
    void defaultPolicyThrowsSoMailIsRetried() {
        assertThatThrownBy(() -> gateway(false).generate(classifyRequest()))
                .isInstanceOf(LlmUnavailableException.class);
    }

    @Test
    void explicitOpsFlagEnablesDeterministicDegradation() {
        GenerationResult result = gateway(true).generate(classifyRequest());
        assertThat(result.provider()).isEqualTo("deepseek-fallback");
        assertThat(result.text()).contains("CARD_BLOCK");
        assertThat(result.costInr()).isZero();
    }
}
