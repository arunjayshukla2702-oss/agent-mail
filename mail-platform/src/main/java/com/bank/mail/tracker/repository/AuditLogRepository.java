package com.bank.mail.tracker.repository;

import com.bank.mail.tracker.domain.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    List<AuditLog> findTop500ByResourceTypeAndResourceIdOrderByOccurredAtDesc(String resourceType, String resourceId);
    List<AuditLog> findTop200ByOrderByOccurredAtDesc();
}
