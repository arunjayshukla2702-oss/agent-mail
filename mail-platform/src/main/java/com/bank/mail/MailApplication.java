package com.bank.mail;

import com.bank.mail.shared.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.data.redis.RedisRepositoriesAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Mail AI Automation — single-deployable modular monolith for the Credit Card
 * Management Team. See v3.md and technical-complete-track.md.
 *
 * <p>Modules (enforced by package boundaries): ingestion, classification, banking,
 * rag, llm, generation, ticket, approval, delivery, tracker, feedback, pii, i18n.
 *
 * <p>Redis is used only through {@code StringRedisTemplate} (idempotency), never via
 * Spring Data Redis repositories, so Redis-repository auto-config is excluded — this
 * removes the JPA-vs-Redis store ambiguity that otherwise flagged our JPA
 * repositories (e.g. {@code AuditLogRepository}) at startup.
 */
@SpringBootApplication(exclude = RedisRepositoriesAutoConfiguration.class)
@EnableJpaRepositories(basePackages = "com.bank.mail")
@EnableScheduling
@EnableConfigurationProperties(AppProperties.class)
public class MailApplication {

    public static void main(String[] args) {
        SpringApplication.run(MailApplication.class, args);
    }
}
