package com.bank.mail.llm.advisors;

import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Runs every safety advisor over a candidate draft and produces a single
 * {@link DraftReview} (§7.6). A draft is accepted only when it is PII-safe and
 * sufficiently grounded — the §15.2 invariants "no PII leakage" and "no wrong
 * reply". Tone failures lower confidence but do not block.
 */
@Component
public class OutputAdvisorChain {

    private final PiiLeakAdvisor piiLeakAdvisor;
    private final GroundingAdvisor groundingAdvisor;
    private final ToneAdvisor toneAdvisor;
    private final ConfidenceAdvisor confidenceAdvisor;

    public OutputAdvisorChain(PiiLeakAdvisor piiLeakAdvisor, GroundingAdvisor groundingAdvisor,
                              ToneAdvisor toneAdvisor, ConfidenceAdvisor confidenceAdvisor) {
        this.piiLeakAdvisor = piiLeakAdvisor;
        this.groundingAdvisor = groundingAdvisor;
        this.toneAdvisor = toneAdvisor;
        this.confidenceAdvisor = confidenceAdvisor;
    }

    public DraftReview review(String draft, List<String> contextChunks,
                              String customerSentiment, double classificationConfidence) {
        AdvisorResult pii = piiLeakAdvisor.review(draft);
        AdvisorResult grounding = groundingAdvisor.review(draft, contextChunks);
        AdvisorResult tone = toneAdvisor.review(draft, customerSentiment);

        double confidence = confidenceAdvisor.calibrate(classificationConfidence, grounding.score(), tone.pass());
        boolean accept = pii.pass() && grounding.pass();

        return new DraftReview(accept, pii.pass(), grounding.score(), tone.pass(), confidence,
                List.of(pii, grounding, tone));
    }
}
