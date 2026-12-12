package com.bank.mail.delivery.client;

/**
 * Outbound mail abstraction (§19.3 / §5). Default impl is {@link StubMailSender};
 * the real {@code GraphMailSender} (Microsoft Graph sendMail) activates with
 * {@code app.graph.enabled=true}.
 */
public interface MailSender {

    /**
     * @return provider message id (used as the idempotent outbound key, §15.4)
     */
    String send(String to, String subject, String body, String conversationId);
}
