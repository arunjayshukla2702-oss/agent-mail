package com.bank.mail.shared.log;

import ch.qos.logback.classic.pattern.MessageConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import com.bank.mail.pii.PiiPatterns;

/**
 * Defence-in-depth log masking (§16.1): a logback pattern converter that strips
 * card numbers, PAN, Aadhaar, phone and labelled CVV/OTP from every log line —
 * even if a developer accidentally logs an unmasked value. Registered as the
 * {@code mmsg} conversion word in {@code logback-spring.xml}.
 */
public class PiiLogMaskingConverter extends MessageConverter {

    @Override
    public String convert(ILoggingEvent event) {
        String message = super.convert(event);
        if (message == null || message.isEmpty()) {
            return message;
        }
        String out = message;
        out = PiiPatterns.CVV.matcher(out).replaceAll("[CVV]");
        out = PiiPatterns.OTP.matcher(out).replaceAll("[OTP]");
        out = PiiPatterns.CARD.matcher(out).replaceAll(m -> {
            String digits = m.group().replaceAll("\\D", "");
            return digits.length() >= 13 ? "****" + digits.substring(digits.length() - 4) : m.group();
        });
        out = PiiPatterns.AADHAAR.matcher(out).replaceAll("[AADHAAR]");
        out = PiiPatterns.PAN.matcher(out).replaceAll("[PAN]");
        out = PiiPatterns.PHONE.matcher(out).replaceAll("[PHONE]");
        return out;
    }
}
