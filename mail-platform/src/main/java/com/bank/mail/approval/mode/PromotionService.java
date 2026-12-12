package com.bank.mail.approval.mode;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Evaluates the §11A.3 auto-promotion criteria for a category. The hard gates
 * (zero hallucination incidents, zero wrong-send incidents) are enforced from the
 * self-tracker; CSAT / edit-rate / SLA trends are reported as a snapshot (the full
 * 90-day windows land with the weekly self-learning job).
 */
@Service
public class PromotionService {

    private final NamedParameterJdbcTemplate jdbc;

    public PromotionService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> readiness(String categoryCode) {
        MapSqlParameterSource p = new MapSqlParameterSource("cat", categoryCode);

        long tickets = count("SELECT count(*) FROM ticket WHERE category_code = :cat", p);
        long resolved = count("SELECT count(*) FROM ticket WHERE category_code = :cat AND status IN ('RESOLVED','CLOSED')", p);
        long slaBreaches = count("SELECT count(*) FROM ticket WHERE category_code = :cat AND sla_breached = true", p);
        long hallucinations = count(
                "SELECT count(*) FROM incident_record i JOIN ticket t ON t.id = i.ticket_id "
                        + "WHERE t.category_code = :cat AND i.type = 'hallucination'", p);
        long wrongSends = count(
                "SELECT count(*) FROM incident_record i JOIN ticket t ON t.id = i.ticket_id "
                        + "WHERE t.category_code = :cat AND i.type = 'wrong_send'", p);
        long piiLeaks = count(
                "SELECT count(*) FROM incident_record i JOIN ticket t ON t.id = i.ticket_id "
                        + "WHERE t.category_code = :cat AND i.type = 'pii_leak'", p);

        double slaBreachRate = tickets == 0 ? 0.0 : (double) slaBreaches / tickets;
        boolean hardGatesMet = hallucinations == 0 && wrongSends == 0 && piiLeaks == 0;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("category", categoryCode);
        out.put("tickets", tickets);
        out.put("resolved", resolved);
        out.put("hallucinationIncidents", hallucinations);
        out.put("wrongSendIncidents", wrongSends);
        out.put("piiLeakIncidents", piiLeaks);
        out.put("slaBreachRate", round(slaBreachRate));
        out.put("hardGatesMet", hardGatesMet);
        out.put("eligibleForPromotion", hardGatesMet && slaBreachRate < 0.01);
        return out;
    }

    private long count(String sql, MapSqlParameterSource p) {
        Long v = jdbc.queryForObject(sql, p, Long.class);
        return v == null ? 0L : v;
    }

    private double round(double v) {
        return Math.round(v * 1000.0) / 1000.0;
    }
}
