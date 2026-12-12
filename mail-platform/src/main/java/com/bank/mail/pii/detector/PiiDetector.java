package com.bank.mail.pii.detector;

import com.bank.mail.pii.PiiPatterns;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Scans LLM output (and any outbound text) for residual PII before it can reach
 * a customer or a log — the post-call half of §16.1 / the PiiLeakAdvisor (§7.6).
 */
@Component
public class PiiDetector {

    /** @return all PII findings in the text (empty = clean). */
    public List<PiiFinding> scan(String text) {
        List<PiiFinding> findings = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return findings;
        }
        collect(findings, "CVV", PiiPatterns.CVV, text);
        collect(findings, "OTP", PiiPatterns.OTP, text);
        collect(findings, "CARD", PiiPatterns.CARD, text);
        collect(findings, "AADHAAR", PiiPatterns.AADHAAR, text);
        collect(findings, "PHONE", PiiPatterns.PHONE, text);
        collect(findings, "PAN", PiiPatterns.PAN, text);
        return findings;
    }

    /** Convenience: is the text free of PII leaks? */
    public boolean isClean(String text) {
        return scan(text).isEmpty();
    }

    private void collect(List<PiiFinding> findings, String type, Pattern pattern, String text) {
        Matcher m = pattern.matcher(text);
        while (m.find()) {
            // For CARD, a masked "****1234" should not count as a leak.
            String match = m.group();
            if ("CARD".equals(type) && match.replaceAll("\\D", "").length() <= 4) {
                continue;
            }
            findings.add(new PiiFinding(type, redactSample(match)));
        }
    }

    private String redactSample(String s) {
        // Keep only enough to be useful in an incident record, never the full value.
        String digits = s.replaceAll("\\D", "");
        if (digits.length() >= 4) {
            return "…" + digits.substring(digits.length() - 4);
        }
        return s.length() <= 3 ? s : s.substring(0, 3) + "…";
    }
}
