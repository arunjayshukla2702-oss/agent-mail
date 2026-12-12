package com.bank.mail.llm.gateway;

/**
 * A single chat turn. {@code role} is one of {@code system}, {@code user},
 * {@code assistant}. Content must already be PII-masked (§7.2).
 */
public record ChatMessage(String role, String content) {

    public static ChatMessage system(String content) { return new ChatMessage("system", content); }
    public static ChatMessage user(String content)   { return new ChatMessage("user", content); }
    public static ChatMessage assistant(String content) { return new ChatMessage("assistant", content); }
}
