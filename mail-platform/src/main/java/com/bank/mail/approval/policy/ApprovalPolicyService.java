package com.bank.mail.approval.policy;

import com.bank.mail.approval.mode.OperationMode;
import com.bank.mail.ticket.domain.Level;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Reads/writes the DB-driven approval matrix (§12). Provides a safe default when a
 * category has no explicit row so the pipeline never blocks on missing config.
 */
@Service
public class ApprovalPolicyService {

    private final ApprovalPolicyRepository repository;

    public ApprovalPolicyService(ApprovalPolicyRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public ApprovalPolicy forCategory(String categoryCode) {
        return repository.findByCategoryCodeAndSubCategoryCodeIsNull(categoryCode)
                .orElseGet(() -> defaultPolicy(categoryCode));
    }

    @Transactional(readOnly = true)
    public List<ApprovalPolicy> all() {
        return repository.findAllByOrderByCategoryCodeAsc();
    }

    @Transactional
    public ApprovalPolicy save(ApprovalPolicy policy) {
        return repository.save(policy);
    }

    public int slaHours(String categoryCode) {
        Integer hours = forCategory(categoryCode).getSlaHours();
        return hours == null ? 8 : hours;
    }

    public int reopenWindowDays(String categoryCode) {
        return forCategory(categoryCode).getReopenWindowDays();
    }

    public Level minApproverLevel(String categoryCode) {
        Level level = forCategory(categoryCode).getMinApproverLevel();
        return level == null ? Level.MONITORING : level;
    }

    private ApprovalPolicy defaultPolicy(String categoryCode) {
        ApprovalPolicy p = new ApprovalPolicy();
        p.setCategoryCode(categoryCode);
        p.setAutoAck(true);
        p.setDefaultMode(OperationMode.MANUAL);
        p.setMaxModeAllowed(OperationMode.MANUAL);
        p.setMinApproverLevel(Level.MONITORING);
        p.setReopenWindowDays(14);
        p.setSlaHours(24);
        return p;
    }
}
