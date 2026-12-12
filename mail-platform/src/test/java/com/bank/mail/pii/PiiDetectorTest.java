package com.bank.mail.pii;

import com.bank.mail.pii.detector.PiiDetector;
import com.bank.mail.pii.masker.PiiMasker;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PiiDetectorTest {

    private final PiiDetector detector = new PiiDetector();
    private final PiiMasker masker = new PiiMasker();

    @Test
    void flagsRawCardNumber() {
        assertThat(detector.isClean("Your card 4111111111111234 is active")).isFalse();
    }

    @Test
    void maskedTextIsClean() {
        String masked = masker.maskForLlm("card 4111111111111234, PAN ABCDE1234F, phone 9876543210");
        assertThat(detector.isClean(masked)).isTrue();
    }

    @Test
    void maskedLastFourIsNotALeak() {
        assertThat(detector.isClean("We blocked the card ending ****1234.")).isTrue();
    }

    @Test
    void cleanReplyHasNoFindings() {
        assertThat(detector.scan("Dear customer, your replacement card will arrive in 3 days.")).isEmpty();
    }
}
