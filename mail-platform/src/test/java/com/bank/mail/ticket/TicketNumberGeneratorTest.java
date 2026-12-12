package com.bank.mail.ticket;

import com.bank.mail.ticket.service.TicketNumberGenerator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TicketNumberGeneratorTest {

    // format() does not touch the DB; next() (sequence-backed) is covered by the
    // gated PipelineIntegrationTest against real Postgres.
    private final TicketNumberGenerator generator = new TicketNumberGenerator(null);

    @Test
    void formatsLikeSpecExample() {
        assertThat(generator.format(2026, 4, 1183)).isEqualTo("CC-2026-04-1183");
    }

    @Test
    void padsSequenceAndMonth() {
        assertThat(generator.format(2026, 1, 7)).isEqualTo("CC-2026-01-0007");
    }
}
