package com.bank.mail.pii.detector;

/** A single PII match discovered when scanning text. */
public record PiiFinding(String type, String sample) { }
