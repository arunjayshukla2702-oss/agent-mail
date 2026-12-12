package com.bank.mail.llm.advisors;

import org.springframework.stereotype.Component;

/**
 * Checks that the draft's register matches the customer's emotion (§7.6). For a
 * distressed/angry customer the reply should carry empathy/assurance language.
 */
@Component
public class ToneAdvisor {

    private static final String[] EMPATHY = {
            "apolog", "understand", "assure", "sorry", "rest assured", "we have", "priority"
    };

    public AdvisorResult review(String draft, String customerSentiment) {
        boolean needsEmpathy = "distressed".equals(customerSentiment) || "angry".equals(customerSentiment);
        if (!needsEmpathy) {
            return new AdvisorResult("ToneAdvisor", true, 1.0, "neutral/positive tone acceptable");
        }
        String lower = draft == null ? "" : draft.toLowerCase();
        for (String token : EMPATHY) {
            if (lower.contains(token)) {
                return new AdvisorResult("ToneAdvisor", true, 1.0, "empathy language present");
            }
        }
        return new AdvisorResult("ToneAdvisor", false, 0.4,
                "distressed customer but draft lacks empathy/assurance language");
    }
}
