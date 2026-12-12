package com.bank.mail.llm;

import com.bank.mail.llm.advisors.ConfidenceAdvisor;
import com.bank.mail.llm.advisors.DraftReview;
import com.bank.mail.llm.advisors.GroundingAdvisor;
import com.bank.mail.llm.advisors.OutputAdvisorChain;
import com.bank.mail.llm.advisors.PiiLeakAdvisor;
import com.bank.mail.llm.advisors.ToneAdvisor;
import com.bank.mail.pii.detector.PiiDetector;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class OutputAdvisorChainTest {

    private final OutputAdvisorChain chain = new OutputAdvisorChain(
            new PiiLeakAdvisor(new PiiDetector()),
            new GroundingAdvisor(),
            new ToneAdvisor(),
            new ConfidenceAdvisor());

    @Test
    void rejectsDraftThatLeaksPii() {
        DraftReview review = chain.review(
                "Your card 4111111111111234 is now blocked.",
                List.of("card block policy"), "distressed", 0.9);
        assertThat(review.piiSafe()).isFalse();
        assertThat(review.accept()).isFalse();
    }

    @Test
    void acceptsGroundedGenericReply() {
        DraftReview review = chain.review(
                "Dear Customer, we have received your request and assure you it is our priority.",
                List.of("we acknowledge within 24 hours"), "distressed", 0.9);
        assertThat(review.piiSafe()).isTrue();
        assertThat(review.accept()).isTrue();
        assertThat(review.toneMatch()).isTrue();
        assertThat(review.confidence()).isGreaterThan(0.7);
    }

    @Test
    void flagsUnsupportedNumericClaim() {
        DraftReview review = chain.review(
                "Your refund of 9999 rupees will arrive in 45 business days.",
                List.of("refunds are processed within 7 business days"), "neutral", 0.8);
        assertThat(review.groundingScore()).isLessThan(0.6);
        assertThat(review.accept()).isFalse();
    }
}
