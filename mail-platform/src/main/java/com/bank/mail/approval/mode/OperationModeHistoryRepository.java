package com.bank.mail.approval.mode;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OperationModeHistoryRepository extends JpaRepository<OperationModeHistory, Long> {
    List<OperationModeHistory> findTop200ByOrderByChangedAtDesc();
    List<OperationModeHistory> findByCategoryCodeOrderByChangedAtDesc(String categoryCode);
}
