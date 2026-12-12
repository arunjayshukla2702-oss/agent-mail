package com.bank.mail.ticket;

import com.bank.mail.ticket.domain.TicketStatus;
import com.bank.mail.ticket.service.ReopenEvaluator;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ReopenEvaluatorTest {

    private final ReopenEvaluator evaluator = new ReopenEvaluator();
    private final Instant now = Instant.parse("2026-07-01T00:00:00Z");

    @Test
    void noMatchCreatesNewTicket() {
        assertThat(evaluator.decide(null, null, 30, now)).isEqualTo(ReopenEvaluator.Decision.NEW);
    }

    @Test
    void closedWithinWindowReopens() {
        Instant closed = now.minus(Duration.ofDays(25));
        assertThat(evaluator.decide(TicketStatus.CLOSED, closed, 30, now)).isEqualTo(ReopenEvaluator.Decision.REOPEN);
    }

    @Test
    void closedBeyondWindowCreatesNew() {
        Instant closed = now.minus(Duration.ofDays(25));
        // General-enquiry style 14-day window → 25 days is too old (§20.4)
        assertThat(evaluator.decide(TicketStatus.CLOSED, closed, 14, now)).isEqualTo(ReopenEvaluator.Decision.NEW);
    }

    @Test
    void fraudNinetyDayWindowReopens() {
        Instant closed = now.minus(Duration.ofDays(80));
        assertThat(evaluator.decide(TicketStatus.RESOLVED, closed, 90, now)).isEqualTo(ReopenEvaluator.Decision.REOPEN);
    }

    @Test
    void liveTicketAppends() {
        assertThat(evaluator.decide(TicketStatus.IN_PROGRESS, null, 30, now)).isEqualTo(ReopenEvaluator.Decision.APPEND);
    }
}
