package com.bank.mail.shared.observability;

import com.bank.mail.delivery.outbox.OutboundMessage;
import com.bank.mail.delivery.outbox.OutboundMessageRepository;
import com.bank.mail.ticket.domain.TicketStatus;
import com.bank.mail.ticket.repository.TicketRepository;
import com.bank.mail.tracker.repository.GenerationRecordRepository;
import com.bank.mail.tracker.repository.IncidentRecordRepository;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

/**
 * Prometheus gauges for the operational KPIs the review asked for (§H): tickets by
 * key status, open incidents, pending outbox sends, LLM spend. Bound to repository
 * counts at scrape time — no changes to the business hot path.
 */
@Component
public class DomainMetrics {

    private final MeterRegistry registry;
    private final TicketRepository ticketRepo;
    private final IncidentRecordRepository incidentRepo;
    private final OutboundMessageRepository outboxRepo;
    private final GenerationRecordRepository generationRepo;

    public DomainMetrics(MeterRegistry registry, TicketRepository ticketRepo,
                         IncidentRecordRepository incidentRepo, OutboundMessageRepository outboxRepo,
                         GenerationRecordRepository generationRepo) {
        this.registry = registry;
        this.ticketRepo = ticketRepo;
        this.incidentRepo = incidentRepo;
        this.outboxRepo = outboxRepo;
        this.generationRepo = generationRepo;
    }

    @PostConstruct
    void bind() {
        registry.gauge("geniusmail.tickets.total", ticketRepo, TicketRepository::count);
        registry.gauge("geniusmail.tickets.resolved", ticketRepo,
                r -> r.countByStatus(TicketStatus.RESOLVED));
        registry.gauge("geniusmail.tickets.inprogress", ticketRepo,
                r -> r.countByStatus(TicketStatus.IN_PROGRESS));
        registry.gauge("geniusmail.tickets.pending_second_approval", ticketRepo,
                r -> r.countByStatus(TicketStatus.PENDING_SECOND_APPROVAL));
        registry.gauge("geniusmail.incidents.open", incidentRepo,
                r -> r.findByResolvedAtIsNullOrderByDetectedAtDesc().size());
        registry.gauge("geniusmail.outbox.pending", outboxRepo,
                r -> r.countByStatus(OutboundMessage.Status.PENDING.name()));
        registry.gauge("geniusmail.outbox.failed", outboxRepo,
                r -> r.countByStatus(OutboundMessage.Status.FAILED.name()));
        registry.gauge("geniusmail.llm.cost_inr_total", generationRepo,
                r -> r.totalCostInr() == null ? 0.0 : r.totalCostInr().doubleValue());
    }
}
