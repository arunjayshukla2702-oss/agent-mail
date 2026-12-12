package com.bank.mail.pii;

import java.util.regex.Pattern;

/**
 * Centralised PII detection patterns (§16.1). Used by both the {@code masker}
 * (pre-LLM, pre-log) and the {@code detector} (post-LLM output scan).
 *
 * <p>CVV/CVC, OTP, PIN and passwords are stripped at ingestion and never logged,
 * never sent to the LLM (§16.1).
 */
public final class PiiPatterns {

    private PiiPatterns() { }

    /** 13-19 digit card number, optionally separated by spaces/dashes. */
    public static final Pattern CARD = Pattern.compile("\\b(?:\\d[ -]?){13,19}\\b");

    /** Indian income-tax PAN: 5 letters, 4 digits, 1 letter (e.g. ABCDE1234F). */
    public static final Pattern PAN = Pattern.compile("\\b[A-Z]{5}[0-9]{4}[A-Z]\\b");

    /** Aadhaar: 12 digits, often grouped 4-4-4. */
    public static final Pattern AADHAAR = Pattern.compile("\\b\\d{4}\\s?\\d{4}\\s?\\d{4}\\b");

    /** Indian mobile: optional +91/0 prefix then a 10-digit number starting 6-9. */
    public static final Pattern PHONE = Pattern.compile("\\b(?:\\+91[- ]?|0)?[6-9]\\d{9}\\b");

    public static final Pattern EMAIL = Pattern.compile("\\b[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}\\b");

    /** CVV/CVC explicitly labelled. */
    public static final Pattern CVV = Pattern.compile("(?i)\\b(?:cvv|cvc|cvv2)\\b[:\\s-]*\\d{3,4}\\b");

    /** OTP explicitly labelled. */
    public static final Pattern OTP = Pattern.compile("(?i)\\b(?:otp|one[ -]?time[ -]?password)\\b[:\\s-]*\\d{4,8}\\b");

    /** PIN explicitly labelled. */
    public static final Pattern PIN = Pattern.compile("(?i)\\b(?:pin|password)\\b[:\\s-]*\\w{4,}\\b");
}
