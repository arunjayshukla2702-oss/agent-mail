package com.bank.mail.tracker.api;

import com.bank.mail.shared.web.PageResult;
import com.bank.mail.tracker.service.AuditQueryService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Filterable, paginated view of the append-only WORM audit log (§16.2). Route-gated
 * to ADMIN / COMPLIANCE / AUDITOR in SecurityConfig.
 */
@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    private final AuditQueryService queryService;

    public AuditController(AuditQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping
    public PageResult<Map<String, Object>> search(
            @RequestParam(required = false) String actorType,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String resourceType,
            @RequestParam(required = false) String resourceId,
            @RequestParam(required = false) String actorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return queryService.search(
                new AuditQueryService.Filters(actorType, action, resourceType, resourceId, actorId, from, to, q),
                page, size);
    }

    /** Distinct actor types / actions / resource types for the filter dropdowns. */
    @GetMapping("/facets")
    public Map<String, List<String>> facets() {
        return queryService.facets();
    }
}
