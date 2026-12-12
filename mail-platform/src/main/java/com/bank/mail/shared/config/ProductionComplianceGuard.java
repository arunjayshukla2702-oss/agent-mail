package com.bank.mail.shared.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Fails fast in the {@code prod} profile on compliance-unsafe configuration (§16):
 * a non-ZDR / non-India-localized LLM (DeepSeek), permit-all security, or a default
 * secret. A regulated production deployment must use a ZDR provider or the on-prem
 * {@code local} model, real auth, and injected secrets.
 */
@Component
@Profile("prod")
public class ProductionComplianceGuard implements ApplicationListener<ApplicationReadyEvent> {

    private static final Logger log = LoggerFactory.getLogger(ProductionComplianceGuard.class);
    private static final String DEFAULT_TOKEN = "change-me-genius-mail-demo-secret-0123456789";

    private final AppProperties props;

    public ProductionComplianceGuard(AppProperties props) {
        this.props = props;
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        String provider = props.getLlm().getProvider();
        if ("deepseek".equalsIgnoreCase(provider) || "stub".equalsIgnoreCase(provider)) {
            fail("app.llm.provider=" + provider + " is not permitted in prod (no ZDR / not on-prem). "
                    + "Use 'claude' (ZDR) or 'local' (on-prem Qwen/vLLM).");
        }
        if (props.getSecurity().isPermitAll()) {
            fail("app.security.mode=permit-all is not permitted in prod.");
        }
        if (DEFAULT_TOKEN.equals(props.getSecurity().getTokenSecret())) {
            fail("Default token secret detected — set APP_TOKEN_SECRET from Vault/KMS in prod.");
        }
        log.info("Production compliance guard passed (provider={}, security={}).",
                provider, props.getSecurity().getMode());
    }

    private void fail(String reason) {
        throw new IllegalStateException("PRODUCTION COMPLIANCE VIOLATION: " + reason);
    }
}
