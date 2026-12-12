package com.bank.mail.tracker.api;

import com.bank.mail.ticket.domain.TicketStatus;
import com.bank.mail.ticket.repository.TicketRepository;
import com.bank.mail.tracker.repository.GenerationRecordRepository;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Live KPI dashboard API (§19.1 /analytics). */
@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final TicketRepository ticketRepo;
    private final GenerationRecordRepository generationRepo;
    private final NamedParameterJdbcTemplate jdbc;

    public AnalyticsController(TicketRepository ticketRepo, GenerationRecordRepository generationRepo,
                               NamedParameterJdbcTemplate jdbc) {
        this.ticketRepo = ticketRepo;
        this.generationRepo = generationRepo;
        this.jdbc = jdbc;
    }

    @GetMapping("/overview")
    public Map<String, Object> overview() {
        Map<String, Object> byStatus = new LinkedHashMap<>();
        for (TicketStatus status : TicketStatus.values()) {
            byStatus.put(status.name(), ticketRepo.countByStatus(status));
        }
        Map<String, Object> kpis = new LinkedHashMap<>();
        kpis.put("totalTickets", ticketRepo.count());
        kpis.put("byStatus", byStatus);
        kpis.put("totalGenerations", generationRepo.count());
        kpis.put("totalCostInr", generationRepo.totalCostInr());
        kpis.put("knowledgeChunks", count("SELECT count(*) FROM knowledge_chunk"));
        kpis.put("knowledgeFromTickets", count(
                "SELECT count(*) FROM knowledge_chunk WHERE source = 'prior_ticket'"));
        return kpis;
    }

    private long count(String sql) {
        Long v = jdbc.queryForObject(sql, new MapSqlParameterSource(), Long.class);
        return v == null ? 0L : v;
    }

    @GetMapping("/by-category")
    public List<Map<String, Object>> byCategory() {
        return ticketRepo.countGroupedByCategory().stream()
                .map(c -> Map.<String, Object>of("category", c.getCategory() == null ? "UNCLASSIFIED" : c.getCategory(),
                        "count", c.getCnt()))
                .toList();
    }
}
