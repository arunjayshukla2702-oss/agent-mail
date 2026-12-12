package com.bank.mail.approval.mode;

import com.bank.mail.approval.policy.ApprovalPolicy;
import com.bank.mail.approval.policy.ApprovalPolicyService;
import com.bank.mail.shared.exception.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resolves and changes the per-category operation mode (§11A). The effective mode
 * is always capped by the policy ceiling {@code max_mode_allowed} — categories like
 * Fraud / Legal Notice are physically prevented from going beyond MANUAL (§11A.5,
 * §16.5 "Operation Mode ceiling").
 */
@Service
public class OperationModeService {

    private final OperationModeConfigRepository repository;
    private final OperationModeHistoryRepository historyRepository;
    private final ApprovalPolicyService policyService;

    public OperationModeService(OperationModeConfigRepository repository,
                                OperationModeHistoryRepository historyRepository,
                                ApprovalPolicyService policyService) {
        this.repository = repository;
        this.historyRepository = historyRepository;
        this.policyService = policyService;
    }

    /** Configured mode for a category, capped by the policy ceiling. Defaults MANUAL. */
    @Transactional(readOnly = true)
    public OperationMode effectiveMode(String categoryCode) {
        OperationMode configured = repository.findByCategoryCodeAndSubCategoryCodeIsNull(categoryCode)
                .map(OperationModeConfig::getMode)
                .orElse(OperationMode.MANUAL);
        OperationMode ceiling = policyService.forCategory(categoryCode).getMaxModeAllowed();
        return configured.withinCeiling(ceiling) ? configured : ceiling;
    }

    @Transactional(readOnly = true)
    public BigDecimal autoThreshold(String categoryCode) {
        return repository.findByCategoryCodeAndSubCategoryCodeIsNull(categoryCode)
                .map(OperationModeConfig::getAutoConfidenceThreshold)
                .orElseGet(() -> policyService.forCategory(categoryCode).getAutoConfidenceThreshold());
    }

    @Transactional(readOnly = true)
    public List<OperationModeConfig> all() {
        return repository.findAllByOrderByCategoryCodeAsc();
    }

    /** Change the mode for a category, enforcing the policy ceiling. Admin/Compliance only. */
    @Transactional
    public OperationModeConfig setMode(String categoryCode, OperationMode requested) {
        return apply(categoryCode, requested, null, "manual mode change", null, false);
    }

    /**
     * Promote a category to a more autonomous mode (§11A.3) with a 7-day shadow
     * period and an audited history entry. Enforces the policy ceiling — categories
     * like Fraud / Legal can never be promoted beyond MANUAL.
     */
    @Transactional
    public OperationModeConfig promote(String categoryCode, OperationMode target, java.util.UUID promotedBy,
                                       String reason, String evidenceUrl) {
        return apply(categoryCode, target, promotedBy, reason, evidenceUrl, true);
    }

    private OperationModeConfig apply(String categoryCode, OperationMode requested, java.util.UUID actor,
                                      String reason, String evidenceUrl, boolean promotion) {
        ApprovalPolicy policy = policyService.forCategory(categoryCode);
        if (!requested.withinCeiling(policy.getMaxModeAllowed())) {
            throw new BusinessException("Mode " + requested + " exceeds policy ceiling "
                    + policy.getMaxModeAllowed() + " for category " + categoryCode);
        }
        OperationModeConfig config = repository.findByCategoryCodeAndSubCategoryCodeIsNull(categoryCode)
                .orElseGet(() -> {
                    OperationModeConfig c = new OperationModeConfig();
                    c.setCategoryCode(categoryCode);
                    return c;
                });
        OperationMode old = config.getMode();
        config.setMode(requested);
        if (promotion) {
            config.setPromotedAt(java.time.Instant.now());
            config.setPromotedBy(actor);
            // 7-day shadow run before full go-live (§11A.3).
            config.setShadowUntil(java.time.Instant.now().plus(java.time.Duration.ofDays(7)));
        }
        OperationModeConfig saved = repository.save(config);

        OperationModeHistory history = new OperationModeHistory();
        history.setCategoryCode(categoryCode);
        history.setOldMode(old == null ? null : old.name());
        history.setNewMode(requested.name());
        history.setChangedBy(actor);
        history.setReason(reason);
        history.setEvidenceUrl(evidenceUrl);
        historyRepository.save(history);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<OperationModeHistory> history() {
        return historyRepository.findTop200ByOrderByChangedAtDesc();
    }
}
