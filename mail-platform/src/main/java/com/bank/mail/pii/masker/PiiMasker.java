package com.bank.mail.pii.masker;

import com.bank.mail.pii.PiiPatterns;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;

/**
 * Redacts PII before anything leaves the trust boundary — every LLM call, every
 * log line, every persisted body (§7.2, §16.1). CVV/OTP/PIN are removed outright;
 * card numbers are reduced to their last four digits.
 *
 * <p>Order matters: keyword-labelled secrets (CVV/OTP/PIN) are stripped first,
 * then card numbers (longest digit runs), then Aadhaar, phone, PAN and email.
 */
@Component
public class PiiMasker {

    /** Mask all PII in free text for safe LLM input / logging / storage. */
    public String maskForLlm(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String out = text;
        out = PiiPatterns.CVV.matcher(out).replaceAll("[CVV_REDACTED]");
        out = PiiPatterns.OTP.matcher(out).replaceAll("[OTP_REDACTED]");
        out = PiiPatterns.PIN.matcher(out).replaceAll("[PIN_REDACTED]");
        out = maskCards(out);
        out = PiiPatterns.AADHAAR.matcher(out).replaceAll("[AADHAAR_REDACTED]");
        out = PiiPatterns.PHONE.matcher(out).replaceAll("[PHONE_REDACTED]");
        out = PiiPatterns.PAN.matcher(out).replaceAll("[PAN_REDACTED]");
        out = PiiPatterns.EMAIL.matcher(out).replaceAll("[EMAIL_REDACTED]");
        return out;
    }

    /** Replace each card number with {@code ****<last4>}. */
    public String maskCards(String text) {
        Matcher m = PiiPatterns.CARD.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String digits = m.group().replaceAll("\\D", "");
            String last4 = digits.length() >= 4 ? digits.substring(digits.length() - 4) : digits;
            m.appendReplacement(sb, Matcher.quoteReplacement("****" + last4));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** Extract the last 4 digits of the first card number found, or null. */
    public String extractCardLast4(String text) {
        if (text == null) {
            return null;
        }
        Matcher m = PiiPatterns.CARD.matcher(text);
        if (m.find()) {
            String digits = m.group().replaceAll("\\D", "");
            return digits.length() >= 4 ? digits.substring(digits.length() - 4) : null;
        }
        return null;
    }

    /** Mask a display name: "Asha Kumar" → "A*** K***". */
    public String maskName(String name) {
        if (name == null || name.isBlank()) {
            return name;
        }
        String[] parts = name.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            String p = parts[i];
            sb.append(Character.toUpperCase(p.charAt(0))).append("***");
        }
        return sb.toString();
    }

    /** Mask an email to {@code a***@domain} for UI display. */
    public String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        String domain = email.substring(at);
        String head = local.isEmpty() ? "" : String.valueOf(local.charAt(0));
        return head + "***" + domain;
    }
}
