package com.bank.mail.ticket.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * Generates human-friendly ticket numbers like {@code CC-2026-04-1183} (§8.2),
 * backed by the {@code ticket_number_seq} DB sequence (V7) — atomic under
 * concurrent ingestion (poller + webhook + manual pump can all create at once).
 */
@Component
public class TicketNumberGenerator {

    private static final String PREFIX = "CC";

    private final JdbcTemplate jdbc;

    public TicketNumberGenerator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String format(int year, int month, long sequence) {
        return String.format("%s-%04d-%02d-%04d", PREFIX, year, month, sequence);
    }

    /** Next number for the current month from the DB sequence (concurrency-safe). */
    public String next() {
        Long seq = jdbc.queryForObject("SELECT nextval('ticket_number_seq')", Long.class);
        LocalDate today = LocalDate.now(ZoneOffset.ofHoursMinutes(5, 30));
        return format(today.getYear(), today.getMonthValue(), seq == null ? 0 : seq);
    }
}
