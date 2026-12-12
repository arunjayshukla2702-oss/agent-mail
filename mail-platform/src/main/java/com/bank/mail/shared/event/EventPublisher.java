package com.bank.mail.shared.event;

/** Publishes durable domain events to the event log. */
public interface EventPublisher {
    void publish(DomainEvent event);
}
