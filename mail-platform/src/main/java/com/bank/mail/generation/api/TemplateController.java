package com.bank.mail.generation.api;

import com.bank.mail.generation.domain.PromptTemplate;
import com.bank.mail.generation.repository.PromptTemplateRepository;
import com.bank.mail.shared.security.CurrentUserService;
import com.bank.mail.tracker.service.AuditService;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Prompt-template admin API (§7.5, §19.1) — create / edit / activate from the UI.
 * Route-gated to ADMIN / COMPLIANCE. Activating a template deactivates the other
 * versions in the same category so exactly one is live, and stamps the compliance
 * approver + timestamp; every change is audited.
 */
@RestController
@RequestMapping("/api/v1/templates")
public class TemplateController {

    private final PromptTemplateRepository repository;
    private final CurrentUserService currentUser;
    private final AuditService auditService;

    public TemplateController(PromptTemplateRepository repository, CurrentUserService currentUser,
                              AuditService auditService) {
        this.repository = repository;
        this.currentUser = currentUser;
        this.auditService = auditService;
    }

    @GetMapping
    public List<PromptTemplate> all() {
        return repository.findAll();
    }

    /** Create or update a template. If {@code active=true}, it becomes the sole active one for its category. */
    @PostMapping
    @Transactional
    public PromptTemplate save(@RequestBody TemplateRequest req) {
        UUID actor = currentUser.currentUserOr(null);
        PromptTemplate t = (req.id() != null && !req.id().isBlank())
                ? repository.findById(req.id()).orElseGet(PromptTemplate::new)
                : new PromptTemplate();
        if (t.getId() == null) {
            t.setId(req.id() != null && !req.id().isBlank() ? req.id()
                    : "tpl-" + req.categoryCode().toLowerCase() + "-" + UUID.randomUUID().toString().substring(0, 8));
            t.setCreatedBy(actor);
        }
        t.setCategoryCode(req.categoryCode() == null ? "*" : req.categoryCode());
        t.setSubCategoryCode(req.subCategoryCode());
        t.setVersion(req.version() == null ? "v1" : req.version());
        t.setSystemPrompt(req.systemPrompt());
        t.setUserTemplate(req.userTemplate() == null ? "{{customer_message}}" : req.userTemplate());
        t.setToneProfile(req.toneProfile());
        if (req.active()) {
            activateExclusive(t, actor);
        } else {
            t.setActive(false);
        }
        PromptTemplate saved = repository.save(t);
        auditService.record(actor, "user", "TEMPLATE_SAVED", "prompt_template", saved.getId(),
                Map.of("category", saved.getCategoryCode(), "version", saved.getVersion(), "active", saved.isActive()));
        return saved;
    }

    /** Activate a template (deactivates other versions in its category). */
    @PostMapping("/{id}/activate")
    @Transactional
    public PromptTemplate activate(@PathVariable String id) {
        UUID actor = currentUser.currentUserOr(null);
        PromptTemplate t = repository.findById(id).orElseThrow();
        activateExclusive(t, actor);
        PromptTemplate saved = repository.save(t);
        auditService.record(actor, "user", "TEMPLATE_ACTIVATED", "prompt_template", id,
                Map.of("category", saved.getCategoryCode(), "version", saved.getVersion()));
        return saved;
    }

    private void activateExclusive(PromptTemplate t, UUID actor) {
        repository.findByActiveTrue().stream()
                .filter(other -> other.getCategoryCode().equals(t.getCategoryCode())
                        && !other.getId().equals(t.getId()))
                .forEach(other -> { other.setActive(false); repository.save(other); });
        t.setActive(true);
        t.setApprovedBy(actor);
        t.setApprovedAt(Instant.now());
    }

    public record TemplateRequest(String id, String categoryCode, String subCategoryCode, String version,
                                  String systemPrompt, String userTemplate, String toneProfile, boolean active) { }
}
