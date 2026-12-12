package com.bank.mail.ticket.api;

import com.bank.mail.approval.service.ApprovalOutcome;
import com.bank.mail.approval.service.ApprovalService;
import com.bank.mail.feedback.service.FeedbackService;
import com.bank.mail.shared.security.CurrentUserService;
import com.bank.mail.ticket.api.dto.MessageView;
import com.bank.mail.ticket.api.dto.TicketView;
import com.bank.mail.shared.web.PageResult;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketStatus;
import com.bank.mail.ticket.service.TicketQueryService;
import com.bank.mail.ticket.service.TicketService;
import com.bank.mail.tracker.domain.GenerationRecord;
import com.bank.mail.tracker.repository.GenerationRecordRepository;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Ticket + approval REST API (§19.1). */
@RestController
@RequestMapping("/api/v1/tickets")
public class TicketController {

    private final TicketService ticketService;
    private final TicketQueryService queryService;
    private final ApprovalService approvalService;
    private final FeedbackService feedbackService;
    private final TicketMapper mapper;
    private final GenerationRecordRepository generationRepo;
    private final CurrentUserService currentUser;
    private final com.bank.mail.tracker.service.ErasureService erasureService;

    public TicketController(TicketService ticketService, TicketQueryService queryService,
                            ApprovalService approvalService, FeedbackService feedbackService, TicketMapper mapper,
                            GenerationRecordRepository generationRepo, CurrentUserService currentUser,
                            com.bank.mail.tracker.service.ErasureService erasureService) {
        this.ticketService = ticketService;
        this.queryService = queryService;
        this.approvalService = approvalService;
        this.feedbackService = feedbackService;
        this.mapper = mapper;
        this.generationRepo = generationRepo;
        this.currentUser = currentUser;
        this.erasureService = erasureService;
    }

    @GetMapping
    public List<TicketView> list(@RequestParam(required = false) String status) {
        TicketStatus filter = status == null || status.isBlank() ? null
                : TicketStatus.valueOf(status.toUpperCase());
        return ticketService.list(filter).stream().map(mapper::toView).toList();
    }

    /** Filterable, paginated ticket search — the Tickets module's filter bar (§10.3). */
    @GetMapping("/search")
    public PageResult<TicketView> search(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String level,
            @RequestParam(required = false) String mode,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String sentiment,
            @RequestParam(required = false) Boolean slaBreached,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size,
            @RequestParam(required = false) String sort) {
        Page<Ticket> result = queryService.search(
                new TicketQueryService.Filters(status, category, priority, level, mode, language,
                        sentiment, slaBreached, q, from, to), page, size, sort);
        return PageResult.of(result.map(mapper::toView).getContent(), result.getTotalElements(), page, size);
    }

    /** Distinct values for the ticket filter dropdowns. */
    @GetMapping("/facets")
    public Map<String, List<String>> facets() {
        return queryService.facets();
    }

    @GetMapping("/{id}")
    public TicketView get(@PathVariable UUID id) {
        return mapper.toView(ticketService.require(id));
    }

    @GetMapping("/{id}/messages")
    public List<MessageView> messages(@PathVariable UUID id) {
        return ticketService.messages(id).stream().map(mapper::toView).toList();
    }

    @GetMapping("/{id}/generation")
    public List<Map<String, Object>> generation(@PathVariable UUID id) {
        return generationRepo.findByTicketIdOrderByGeneratedAtDesc(id).stream()
                .map(this::generationSummary).toList();
    }

    @GetMapping("/{id}/diff")
    public Map<String, Object> diff(@PathVariable UUID id) {
        // Latest DRAFT generation vs the current (possibly edited) draft body.
        Ticket ticket = ticketService.require(id);
        GenerationRecord latest = generationRepo.findByTicketIdOrderByGeneratedAtDesc(id).stream()
                .filter(g -> "DRAFT".equals(g.getPurpose()) || "REFORMAT".equals(g.getPurpose()))
                .findFirst().orElse(null);
        String aiDraft = latest == null || latest.getLlmResponse() == null ? null
                : String.valueOf(latest.getLlmResponse().get("text"));
        String current = ticketService.messages(id).stream()
                .filter(m -> m.isAiDraft()).reduce((a, b) -> b).map(m -> m.getBodyRedacted()).orElse(aiDraft);
        return Map.of("ticketNumber", ticket.getTicketNumber(),
                "aiOriginal", aiDraft == null ? "" : aiDraft,
                "current", current == null ? "" : current,
                "changed", aiDraft != null && current != null && !aiDraft.equals(current));
    }

    @PostMapping("/{id}/approve")
    public ApprovalOutcome approve(@PathVariable UUID id, @RequestBody(required = false) ApproveRequest body) {
        ApproveRequest req = body == null ? new ApproveRequest(null, null, false) : body;
        return approvalService.approve(id, currentUser.currentUserOr(req.userId()), req.editedBody(),
                req.manualOverride());
    }

    @PostMapping("/{id}/manual")
    public ApprovalOutcome manual(@PathVariable UUID id, @RequestBody ManualRequest req) {
        return approvalService.manual(id, currentUser.currentUserOr(req.userId()), req.body());
    }

    @PostMapping("/{id}/escalate")
    public ApprovalOutcome escalate(@PathVariable UUID id, @RequestBody(required = false) EscalateRequest body) {
        EscalateRequest req = body == null ? new EscalateRequest(null, null) : body;
        return approvalService.escalate(id, currentUser.currentUserOr(req.userId()), req.reason());
    }

    @PostMapping("/{id}/undo")
    public Map<String, Object> undo(@PathVariable UUID id, @RequestBody UndoRequest req) {
        boolean ok = approvalService.undo(id, req.undoToken());
        return Map.of("undone", ok);
    }

    @PostMapping("/{id}/co-sign")
    public ApprovalOutcome coSign(@PathVariable UUID id, @RequestBody(required = false) CoSignRequest body) {
        CoSignRequest req = body == null ? new CoSignRequest(null) : body;
        return approvalService.coSign(id, currentUser.currentUserOr(req.userId()));
    }

    @PostMapping("/{id}/reject")
    public ApprovalOutcome reject(@PathVariable UUID id, @RequestBody RejectRequest req) {
        return approvalService.reject(id, currentUser.currentUserOr(req.userId()), req.reason());
    }

    @PostMapping("/{id}/reopen")
    public TicketView reopen(@PathVariable UUID id) {
        return mapper.toView(ticketService.reopen(ticketService.require(id)));
    }

    /** Customer CSAT capture (§14.1) — feeds the self-learning loop. */
    @PostMapping("/{id}/csat")
    public Map<String, Object> csat(@PathVariable UUID id, @RequestBody CsatRequest req) {
        feedbackService.captureCsat(id, currentUser.currentUserOr(req.userId()), req.score(), req.comment());
        return Map.of("captured", true);
    }

    /** DPDP right-to-erasure (§16.3) — purge customer content; keep audit metadata. */
    @PostMapping("/{id}/erase")
    public Map<String, Object> erase(@PathVariable UUID id) {
        erasureService.erase(id, currentUser.currentUserOr(null));
        return Map.of("erased", true);
    }

    private Map<String, Object> generationSummary(GenerationRecord g) {
        return Map.ofEntries(
                Map.entry("id", g.getId().toString()),
                Map.entry("purpose", str(g.getPurpose())),
                Map.entry("provider", str(g.getLlmProvider())),
                Map.entry("model", str(g.getLlmModel())),
                Map.entry("confidence", g.getConfidence() == null ? 0 : g.getConfidence()),
                Map.entry("groundingScore", g.getGroundingScore() == null ? 0 : g.getGroundingScore()),
                Map.entry("piiSafe", g.getPiiSafe() != null && g.getPiiSafe()),
                Map.entry("toneMatch", g.getToneMatch() != null && g.getToneMatch()),
                Map.entry("tokenInput", g.getTokenInput() == null ? 0 : g.getTokenInput()),
                Map.entry("tokenOutput", g.getTokenOutput() == null ? 0 : g.getTokenOutput()),
                Map.entry("costInr", g.getCostInr() == null ? 0 : g.getCostInr()),
                Map.entry("generatedAt", String.valueOf(g.getGeneratedAt())));
    }

    private String str(String s) {
        return s == null ? "" : s;
    }

    // --- request bodies ------------------------------------------------------
    public record ApproveRequest(String editedBody, UUID userId, boolean manualOverride) { }
    public record ManualRequest(String body, UUID userId) { }
    public record EscalateRequest(String reason, UUID userId) { }
    public record UndoRequest(String undoToken, UUID userId) { }
    public record CoSignRequest(UUID userId) { }
    public record RejectRequest(String reason, UUID userId) { }
    public record CsatRequest(int score, String comment, UUID userId) { }
}
