package com.bank.mail.tracker.service;

import com.bank.mail.shared.web.PageResult;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Read-side query for the WORM audit log with server-side filtering + pagination
 * (§16.2). Filters compose dynamically so a compliance auditor can slice by actor,
 * action, resource, date window, or free text — the standard enterprise audit view.
 */
@Service
public class AuditQueryService {

    private final NamedParameterJdbcTemplate jdbc;

    public AuditQueryService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Filters(String actorType, String action, String resourceType, String resourceId,
                          String actorId, Instant from, Instant to, String q) { }

    @Transactional(readOnly = true)
    public PageResult<Map<String, Object>> search(Filters f, int page, int size) {
        int p = Math.max(page, 0);
        int s = Math.min(Math.max(size, 1), 200);

        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        MapSqlParameterSource params = new MapSqlParameterSource();
        add(where, params, "actor_type", "actorType", f.actorType());
        add(where, params, "action", "action", f.action());
        add(where, params, "resource_type", "resourceType", f.resourceType());
        add(where, params, "resource_id", "resourceId", f.resourceId());
        if (f.actorId() != null && !f.actorId().isBlank()) {
            where.append(" AND actor_id = CAST(:actorId AS uuid) ");
            params.addValue("actorId", f.actorId());
        }
        if (f.from() != null) {
            where.append(" AND occurred_at >= :from ");
            params.addValue("from", java.sql.Timestamp.from(f.from()));
        }
        if (f.to() != null) {
            where.append(" AND occurred_at <= :to ");
            params.addValue("to", java.sql.Timestamp.from(f.to()));
        }
        if (f.q() != null && !f.q().isBlank()) {
            where.append(" AND (action ILIKE :q OR resource_id ILIKE :q OR details::text ILIKE :q) ");
            params.addValue("q", "%" + f.q().trim() + "%");
        }

        Long total = jdbc.queryForObject("SELECT count(*) FROM audit_log" + where, params, Long.class);
        params.addValue("limit", s).addValue("offset", p * s);
        List<Map<String, Object>> rows = jdbc.query(
                "SELECT id, occurred_at, actor_id, actor_type, action, resource_type, resource_id, details "
                        + "FROM audit_log" + where + " ORDER BY occurred_at DESC LIMIT :limit OFFSET :offset",
                params, (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("occurredAt", rs.getTimestamp("occurred_at").toInstant().toString());
                    m.put("actorId", rs.getString("actor_id"));
                    m.put("actorType", rs.getString("actor_type"));
                    m.put("action", rs.getString("action"));
                    m.put("resourceType", rs.getString("resource_type"));
                    m.put("resourceId", rs.getString("resource_id"));
                    m.put("details", rs.getString("details"));
                    return m;
                });
        return PageResult.of(rows, total == null ? 0 : total, p, s);
    }

    /** Distinct values for the UI filter dropdowns. */
    @Transactional(readOnly = true)
    public Map<String, List<String>> facets() {
        Map<String, List<String>> out = new LinkedHashMap<>();
        out.put("actorTypes", distinct("actor_type"));
        out.put("actions", distinct("action"));
        out.put("resourceTypes", distinct("resource_type"));
        return out;
    }

    private List<String> distinct(String column) {
        return new ArrayList<>(jdbc.getJdbcTemplate().queryForList(
                "SELECT DISTINCT " + column + " FROM audit_log WHERE " + column
                        + " IS NOT NULL ORDER BY 1", String.class));
    }

    private void add(StringBuilder where, MapSqlParameterSource params, String col, String key, String val) {
        if (val != null && !val.isBlank()) {
            where.append(" AND ").append(col).append(" = :").append(key).append(' ');
            params.addValue(key, val);
        }
    }
}
