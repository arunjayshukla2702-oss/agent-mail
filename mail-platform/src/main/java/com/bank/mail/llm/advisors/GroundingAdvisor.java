package com.bank.mail.llm.advisors;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cross-checks specific factual claims in the draft (amounts, day counts) against
 * the retrieved context (§7.6 GroundingAdvisor). A claim that is not supported by
 * any retrieved chunk lowers the grounding score; if grounding is too low the
 * draft is rejected and redrafted / queued for a human (§15.1 #9).
 */
@Component
public class GroundingAdvisor {

    private static final Pattern NUMERIC_CLAIM = Pattern.compile("\\b(\\d+)\\s?(business days|days|hours|%|rupees|rs\\.?|inr)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final double THRESHOLD = 0.6;

    public AdvisorResult review(String draft, List<String> contextChunks) {
        if (draft == null || draft.isBlank()) {
            return new AdvisorResult("GroundingAdvisor", false, 0.0, "empty draft");
        }
        String context = String.join("\n", contextChunks == null ? List.of() : contextChunks).toLowerCase();

        Matcher m = NUMERIC_CLAIM.matcher(draft);
        int total = 0;
        int supported = 0;
        while (m.find()) {
            total++;
            String number = m.group(1);
            if (context.contains(number)) {
                supported++;
            }
        }
        // No specific numeric claims → generic reply, treated as well-grounded.
        double score = total == 0 ? 0.95 : (double) supported / total;
        boolean pass = score >= THRESHOLD;
        return new AdvisorResult("GroundingAdvisor", pass, round(score),
                total == 0 ? "no specific claims to verify"
                        : supported + "/" + total + " numeric claims supported by context");
    }

    private double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
