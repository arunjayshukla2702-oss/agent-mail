package com.bank.mail.security;

import com.bank.mail.shared.config.AppProperties;
import com.bank.mail.shared.security.RbacPrincipal;
import com.bank.mail.shared.security.TokenService;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TokenServiceTest {

    private TokenService service(String secret, int ttlMinutes) {
        AppProperties props = new AppProperties();
        props.getSecurity().setTokenSecret(secret);
        props.getSecurity().setTokenTtlMinutes(ttlMinutes);
        return new TokenService(props);
    }

    private final RbacPrincipal alice = new RbacPrincipal(
            UUID.randomUUID(), "alice", "SEMI_TECH", "SEMI_TECH");

    @Test
    void roundTripsAValidToken() {
        TokenService svc = service("unit-test-secret-0123456789", 60);
        String token = svc.issue(alice);
        Optional<RbacPrincipal> verified = svc.verify(token);
        assertThat(verified).isPresent();
        assertThat(verified.get().username()).isEqualTo("alice");
        assertThat(verified.get().role()).isEqualTo("SEMI_TECH");
        assertThat(verified.get().userId()).isEqualTo(alice.userId());
    }

    @Test
    void rejectsTamperedToken() {
        TokenService svc = service("unit-test-secret-0123456789", 60);
        String token = svc.issue(alice);
        assertThat(svc.verify(token + "x")).isEmpty();
        assertThat(svc.verify("AAAA." + token.split("\\.")[1])).isEmpty();
    }

    @Test
    void rejectsTokenSignedWithDifferentSecret() {
        String token = service("secret-one-0123456789012345", 60).issue(alice);
        assertThat(service("secret-two-0123456789012345", 60).verify(token)).isEmpty();
    }

    @Test
    void rejectsExpiredToken() {
        TokenService svc = service("unit-test-secret-0123456789", -1);   // already expired
        assertThat(svc.verify(svc.issue(alice))).isEmpty();
    }

    @Test
    void rejectsGarbage() {
        TokenService svc = service("unit-test-secret-0123456789", 60);
        assertThat(svc.verify(null)).isEmpty();
        assertThat(svc.verify("")).isEmpty();
        assertThat(svc.verify("not-a-token")).isEmpty();
    }

    @Test
    void handlesRolesWithoutLevel() {
        TokenService svc = service("unit-test-secret-0123456789", 60);
        RbacPrincipal auditor = new RbacPrincipal(UUID.randomUUID(), "auditor", "AUDITOR", null);
        assertThat(svc.verify(svc.issue(auditor)).get().level()).isNull();
    }
}
