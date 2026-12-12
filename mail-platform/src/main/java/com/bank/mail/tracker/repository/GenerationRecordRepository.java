package com.bank.mail.tracker.repository;

import com.bank.mail.tracker.domain.GenerationRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface GenerationRecordRepository extends JpaRepository<GenerationRecord, UUID> {
    List<GenerationRecord> findByTicketIdOrderByGeneratedAtDesc(UUID ticketId);

    @Query("select coalesce(sum(g.costInr), 0) from GenerationRecord g")
    BigDecimal totalCostInr();
}
