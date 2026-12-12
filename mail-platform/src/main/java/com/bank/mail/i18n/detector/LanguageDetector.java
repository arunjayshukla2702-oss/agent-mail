package com.bank.mail.i18n.detector;

import org.springframework.stereotype.Component;

/**
 * Lightweight script-based language detection (§13.1 second pass, simplified).
 * Recognises the Tier-1/1.5 Indian scripts by Unicode block; defaults to English.
 * The real system also uses the email Content-Language header and the LLM.
 */
@Component
public class LanguageDetector {

    public String detect(String text) {
        if (text == null || text.isBlank()) {
            return "en";
        }
        int devanagari = 0, tamil = 0, telugu = 0, bengali = 0, gujarati = 0, arabic = 0, han = 0, total = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isLetter(c)) {
                total++;
                Character.UnicodeBlock block = Character.UnicodeBlock.of(c);
                if (block == Character.UnicodeBlock.DEVANAGARI) devanagari++;
                else if (block == Character.UnicodeBlock.TAMIL) tamil++;
                else if (block == Character.UnicodeBlock.TELUGU) telugu++;
                else if (block == Character.UnicodeBlock.BENGALI) bengali++;
                else if (block == Character.UnicodeBlock.GUJARATI) gujarati++;
                else if (block == Character.UnicodeBlock.ARABIC) arabic++;
                else if (block == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS) han++;
            }
        }
        if (total == 0) {
            return "en";
        }
        // If any Indic/other script forms a meaningful share, return it.
        String best = pickDominant(devanagari, tamil, telugu, bengali, gujarati, arabic, han);
        return best != null ? best : "en";
    }

    private String pickDominant(int dev, int ta, int te, int bn, int gu, int ar, int zh) {
        int max = Math.max(dev, Math.max(ta, Math.max(te, Math.max(bn, Math.max(gu, Math.max(ar, zh))))));
        if (max == 0) return null;
        if (max == dev) return "hi";
        if (max == ta) return "ta";
        if (max == te) return "te";
        if (max == bn) return "bn";
        if (max == gu) return "gu";
        if (max == ar) return "ar";
        if (max == zh) return "zh";
        return null;
    }
}
