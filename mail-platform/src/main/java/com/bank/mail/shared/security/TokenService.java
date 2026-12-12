package com.bank.mail.shared.security;

import com.bank.mail.shared.config.AppProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Stateless HMAC-signed session tokens for the interim built-in RBAC.
 * Format: {@code base64url(userId|username|role|level|expEpochSec).base64url(hmacSha256)}.
 * Will be replaced by the external RBAC product's tokens; only this class and the
 * filter change at integration time.
 */
@Service
public class TokenService {

    private static final String ALG = "HmacSHA256";

    private final SecretKeySpec key;
    private final int ttlMinutes;

    public TokenService(AppProperties props) {
        this.key = new SecretKeySpec(
                props.getSecurity().getTokenSecret().getBytes(StandardCharsets.UTF_8), ALG);
        this.ttlMinutes = props.getSecurity().getTokenTtlMinutes();
    }

    public String issue(RbacPrincipal principal) {
        long exp = Instant.now().plusSeconds(ttlMinutes * 60L).getEpochSecond();
        String payload = String.join("|",
                principal.userId().toString(), principal.username(), principal.role(),
                principal.level() == null ? "-" : principal.level(), String.valueOf(exp));
        String body = b64(payload.getBytes(StandardCharsets.UTF_8));
        return body + "." + b64(hmac(body));
    }

    /** @return the principal if the token is authentic and unexpired. */
    public Optional<RbacPrincipal> verify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        int dot = token.lastIndexOf('.');
        if (dot <= 0) {
            return Optional.empty();
        }
        String body = token.substring(0, dot);
        String sig = token.substring(dot + 1);
        if (!constantTimeEquals(b64(hmac(body)), sig)) {
            return Optional.empty();
        }
        try {
            String[] parts = new String(Base64.getUrlDecoder().decode(body), StandardCharsets.UTF_8).split("\\|");
            if (parts.length != 5 || Instant.now().getEpochSecond() > Long.parseLong(parts[4])) {
                return Optional.empty();
            }
            return Optional.of(new RbacPrincipal(UUID.fromString(parts[0]), parts[1], parts[2],
                    "-".equals(parts[3]) ? null : parts[3]));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance(ALG);
            mac.init(key);
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC failure", e);
        }
    }

    private String b64(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private boolean constantTimeEquals(String a, String b) {
        byte[] x = a.getBytes(StandardCharsets.UTF_8);
        byte[] y = b.getBytes(StandardCharsets.UTF_8);
        if (x.length != y.length) {
            return false;
        }
        int result = 0;
        for (int i = 0; i < x.length; i++) {
            result |= x[i] ^ y[i];
        }
        return result == 0;
    }
}
