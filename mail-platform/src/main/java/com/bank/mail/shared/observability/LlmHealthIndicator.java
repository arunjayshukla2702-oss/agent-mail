package com.bank.mail.shared.observability;

import com.bank.mail.shared.config.AppProperties;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * Readiness of the configured LLM provider (§I). Reports DOWN when a cloud provider
 * is selected without a key (so {@code /actuator/health} is not green while the
 * pipeline cannot actually draft), UP for stub/local or a keyed provider.
 */
@Component
public class LlmHealthIndicator implements HealthIndicator {

    private final AppProperties props;

    public LlmHealthIndicator(AppProperties props) {
        this.props = props;
    }

    @Override
    public Health health() {
        String provider = props.getLlm().getProvider();
        boolean keyed = switch (provider) {
            case "deepseek" -> !props.getLlm().getDeepseekApiKey().isBlank();
            case "claude" -> !props.getLlm().getAnthropicApiKey().isBlank();
            default -> true;   // stub / local need no key
        };
        Health.Builder b = keyed ? Health.up() : Health.down();
        return b.withDetail("provider", provider)
                .withDetail("keyed", keyed)
                .withDetail("fallbackToStub", props.getLlm().isFallbackToStub())
                .build();
    }
}
