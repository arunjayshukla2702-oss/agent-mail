package com.bank.mail.shared.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Default in-process event log used when Kafka is disabled (dev). Re-publishes
 * via Spring's {@link ApplicationEventPublisher} so in-VM listeners still fire.
 */
@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "false", matchIfMissing = true)
public class SpringEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(SpringEventPublisher.class);
    private final ApplicationEventPublisher delegate;

    public SpringEventPublisher(ApplicationEventPublisher delegate) {
        this.delegate = delegate;
    }

    @Override
    public void publish(DomainEvent event) {
        log.debug("event[{}] {} {}#{}", event.eventId(), event.type(), event.aggregate(), event.aggregateId());
        delegate.publishEvent(event);
    }
}
