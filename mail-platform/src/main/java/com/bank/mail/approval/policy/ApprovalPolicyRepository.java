package com.bank.mail.approval.policy;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ApprovalPolicyRepository extends JpaRepository<ApprovalPolicy, UUID> {

    Optional<ApprovalPolicy> findByCategoryCodeAndSubCategoryCodeIsNull(String categoryCode);

    List<ApprovalPolicy> findAllByOrderByCategoryCodeAsc();
}
