package com.bank.mail.pii;

import com.bank.mail.pii.masker.PiiMasker;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PiiMaskerTest {

    private final PiiMasker masker = new PiiMasker();

    @Test
    void masksCardKeepingLastFour() {
        String in = "My card 4111 1111 1111 1234 was charged.";
        String out = masker.maskForLlm(in);
        assertThat(out).contains("****1234");
        assertThat(out).doesNotContain("4111");
    }

    @Test
    void stripsCvvOtpAndPin() {
        String in = "cvv 321 and OTP: 998877 with pin 4567";
        String out = masker.maskForLlm(in);
        assertThat(out).contains("[CVV_REDACTED]");
        assertThat(out).contains("[OTP_REDACTED]");
        assertThat(out).contains("[PIN_REDACTED]");
        assertThat(out).doesNotContain("321");
        assertThat(out).doesNotContain("998877");
    }

    @Test
    void masksPanAadhaarPhoneEmail() {
        String in = "PAN ABCDE1234F, Aadhaar 1234 5678 9012, call 9876543210, mail asha@example.com";
        String out = masker.maskForLlm(in);
        assertThat(out).contains("[PAN_REDACTED]");
        assertThat(out).contains("[AADHAAR_REDACTED]");
        assertThat(out).contains("[PHONE_REDACTED]");
        assertThat(out).contains("[EMAIL_REDACTED]");
        assertThat(out).doesNotContain("ABCDE1234F");
        assertThat(out).doesNotContain("9876543210");
    }

    @Test
    void extractsCardLastFour() {
        assertThat(masker.extractCardLast4("card ending 4111111111111234")).isEqualTo("1234");
        assertThat(masker.extractCardLast4("no card here")).isNull();
    }

    @Test
    void masksDisplayName() {
        assertThat(masker.maskName("Asha Kumar")).isEqualTo("A*** K***");
        assertThat(masker.maskName("Ravi")).isEqualTo("R***");
    }

    @Test
    void masksEmailForDisplay() {
        assertThat(masker.maskEmail("asha.kumar@example.com")).isEqualTo("a***@example.com");
    }

    @Test
    void handlesNullAndBlank() {
        assertThat(masker.maskForLlm(null)).isNull();
        assertThat(masker.maskForLlm("")).isEmpty();
    }
}
