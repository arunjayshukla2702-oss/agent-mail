package com.bank.mail.ticket.service;

import com.bank.mail.approval.mode.OperationMode;
import com.bank.mail.ticket.domain.Level;
import com.bank.mail.ticket.domain.Priority;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketStatus;
import com.bank.mail.ticket.repository.TicketRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Server-side ticket search with composable filters + pagination + sort. Uses JPA
 * Specifications so filters combine safely and the encrypted email field is never
 * exposed as a filter key (§16.1). Backs the Tickets module's filter bar.
 */
@Service
public class TicketQueryService {

    private final TicketRepository repo;

    public TicketQueryService(TicketRepository repo) {
        this.repo = repo;
    }

    public record Filters(String status, String category, String priority, String level, String mode,
                          String language, String sentiment, Boolean slaBreached, String q,
                          Instant from, Instant to) { }

    @Transactional(readOnly = true)
    public Page<Ticket> search(Filters f, int page, int size, String sort) {
        Sort sortSpec = parseSort(sort);
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), sortSpec);
        return repo.findAll(build(f), pageable);
    }

    private Specification<Ticket> build(Filters f) {
        return (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            eqEnum(p, cb, root.get("status"), TicketStatus.class, f.status());
            if (notBlank(f.category())) p.add(cb.equal(root.get("categoryCode"), f.category()));
            eqEnum(p, cb, root.get("priority"), Priority.class, f.priority());
            eqEnum(p, cb, root.get("assignedLevel"), Level.class, f.level());
            eqEnum(p, cb, root.get("operationMode"), OperationMode.class, f.mode());
            if (notBlank(f.language())) p.add(cb.equal(root.get("language"), f.language()));
            if (notBlank(f.sentiment())) p.add(cb.equal(root.get("sentiment"), f.sentiment()));
            if (f.slaBreached() != null) p.add(cb.equal(root.get("slaBreached"), f.slaBreached()));
            if (f.from() != null) p.add(cb.greaterThanOrEqualTo(root.get("openedAt"), f.from()));
            if (f.to() != null) p.add(cb.lessThanOrEqualTo(root.get("openedAt"), f.to()));
            if (notBlank(f.q())) {
                String like = "%" + f.q().trim().toLowerCase() + "%";
                p.add(cb.or(
                        cb.like(cb.lower(root.get("ticketNumber")), like),
                        cb.like(cb.lower(root.get("customerNameMasked")), like),
                        cb.like(cb.lower(root.get("categoryCode")), like)));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    /** Distinct values for the filter dropdowns (enums + live languages). */
    @Transactional(readOnly = true)
    public Map<String, List<String>> facets() {
        Map<String, List<String>> f = new LinkedHashMap<>();
        f.put("statuses", names(TicketStatus.values()));
        f.put("priorities", names(Priority.values()));
        f.put("levels", names(Level.values()));
        f.put("modes", names(OperationMode.values()));
        f.put("languages", repo.distinctLanguages());
        return f;
    }

    private <E extends Enum<E>> void eqEnum(List<Predicate> p, jakarta.persistence.criteria.CriteriaBuilder cb,
                                            jakarta.persistence.criteria.Path<E> path, Class<E> type, String val) {
        if (notBlank(val)) {
            try {
                p.add(cb.equal(path, Enum.valueOf(type, val.toUpperCase())));
            } catch (IllegalArgumentException ignored) {
                // unknown value -> impossible predicate so the result is empty, not a 500
                p.add(cb.disjunction());
            }
        }
    }

    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "openedAt");
        }
        String[] parts = sort.split(",");
        String field = switch (parts[0]) {
            case "opened", "openedAt" -> "openedAt";
            case "sla", "slaDueAt" -> "slaDueAt";
            case "priority" -> "priority";
            case "status" -> "status";
            default -> "openedAt";
        };
        Sort.Direction dir = parts.length > 1 && parts[1].equalsIgnoreCase("asc")
                ? Sort.Direction.ASC : Sort.Direction.DESC;
        return Sort.by(dir, field);
    }

    private List<String> names(Enum<?>[] values) {
        List<String> out = new ArrayList<>();
        for (Enum<?> e : values) {
            out.add(e.name());
        }
        return out;
    }

    private boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }
}
