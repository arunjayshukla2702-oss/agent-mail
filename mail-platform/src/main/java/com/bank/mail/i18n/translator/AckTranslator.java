package com.bank.mail.i18n.translator;

import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Language-aware acknowledgement text (§13.3). Tier-1 languages get a native ack;
 * unsupported languages get an English ack with a courteous opener in the customer's
 * language ("We have received your message in <lang> and will respond in English").
 */
@Component
public class AckTranslator {

    private static final Map<String, String> ACK = Map.of(
            "en", "Hello,\n\nWe have received your message regarding your PNB credit card and logged it as ticket %s. "
                    + "Our team is reviewing it and will respond shortly.\n\nWarm regards,\nPNB Card Services",
            "hi", "नमस्ते,\n\nहमें आपके "
                    + "क्रेडिट कार्ड से "
                    + "संबंधित आपका संदेश "
                    + "प्राप्त हुआ है (टिकट %s)। "
                    + "हमारी टीम इसकी समीक्षा "
                    + "कर रही है और जल्द ही "
                    + "उत्तर देगी।\n\nसस्नेह,\n"
                    + "पीएनबी कार्ड सेवाएँ");

    private static final Map<String, String> OPENER = Map.of(
            "ta", "We have received your message in Tamil and will respond in English for clarity.",
            "te", "We have received your message in Telugu and will respond in English for clarity.",
            "bn", "We have received your message in Bengali and will respond in English for clarity.",
            "gu", "We have received your message in Gujarati and will respond in English for clarity.",
            "ar", "We have received your message in Arabic and will respond in English for clarity.",
            "zh", "We have received your message in Chinese and will respond in English for clarity.");

    /** Acknowledgement for the given detected language and ticket number. */
    public String ack(String language, String ticketNumber) {
        String lang = language == null ? "en" : language;
        if (ACK.containsKey(lang)) {
            return String.format(ACK.get(lang), ticketNumber);
        }
        String opener = OPENER.getOrDefault(lang, "");
        String english = String.format(ACK.get("en"), ticketNumber);
        return opener.isEmpty() ? english : opener + "\n\n" + english;
    }
}
