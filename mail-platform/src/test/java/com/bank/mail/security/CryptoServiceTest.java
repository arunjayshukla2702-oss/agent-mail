package com.bank.mail.security;

import com.bank.mail.shared.config.AppProperties;
import com.bank.mail.shared.security.CryptoService;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CryptoServiceTest {

    private CryptoService svc() {
        AppProperties p = new AppProperties();
        p.getSecurity().setFieldKey("Z2VuaXVzbWFpbC1kZW1vLWZpZWxkLWtleS0zMmJ5dGUh");
        return new CryptoService(p);
    }

    @Test
    void encryptsThenDecryptsRoundTrip() {
        CryptoService c = svc();
        String enc = c.encrypt("asha.kumar@example.com");
        assertThat(enc).startsWith("enc:v1:");
        assertThat(enc).doesNotContain("asha.kumar@example.com");
        assertThat(c.decrypt(enc)).isEqualTo("asha.kumar@example.com");
    }

    @Test
    void ciphertextIsNonDeterministic() {
        CryptoService c = svc();
        assertThat(c.encrypt("same@x.com")).isNotEqualTo(c.encrypt("same@x.com"));
    }

    @Test
    void blindIndexIsDeterministicAndCaseInsensitive() {
        CryptoService c = svc();
        assertThat(c.blindIndex("A@X.com")).isEqualTo(c.blindIndex("a@x.com"));
        assertThat(c.blindIndex("a@x.com")).isNotEqualTo(c.blindIndex("b@x.com"));
    }

    @Test
    void legacyPlaintextPassesThroughDecrypt() {
        assertThat(svc().decrypt("plain@x.com")).isEqualTo("plain@x.com");
        assertThat(svc().encrypt(null)).isNull();
    }
}
