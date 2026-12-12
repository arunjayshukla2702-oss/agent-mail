package com.bank.mail.tracker.repository;

import com.bank.mail.tracker.domain.ApprovalRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ApprovalRecordRepository extends JpaRepository<ApprovalRecord, UUID> {
    List<ApprovalRecord> findByTicketIdOrderByDecisionAtDesc(UUID ticketId);
}
