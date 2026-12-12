package com.bank.mail.approval.api;

import com.bank.mail.approval.policy.ApprovalPolicy;
import com.bank.mail.approval.policy.ApprovalPolicyService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Approval-matrix admin API (§19.1 /policies). Editing requires compliance approval. */
@RestController
@RequestMapping("/api/v1/policies")
public class PolicyController {

    private final ApprovalPolicyService policyService;

    public PolicyController(ApprovalPolicyService policyService) {
        this.policyService = policyService;
    }

    @GetMapping
    public List<ApprovalPolicy> all() {
        return policyService.all();
    }

    @PostMapping
    public ApprovalPolicy save(@RequestBody ApprovalPolicy policy) {
        return policyService.save(policy);
    }
}
