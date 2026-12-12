package com.bank.mail.approval.mode;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OperationModeConfigRepository extends JpaRepository<OperationModeConfig, UUID> {

    Optional<OperationModeConfig> findByCategoryCodeAndSubCategoryCodeIsNull(String categoryCode);

    List<OperationModeConfig> findAllByOrderByCategoryCodeAsc();
}
