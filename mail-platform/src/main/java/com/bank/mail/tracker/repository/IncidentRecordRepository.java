package com.bank.mail.tracker.repository;

import com.bank.mail.tracker.domain.IncidentRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface IncidentRecordRepository extends JpaRepository<IncidentRecord, UUID> {
    List<IncidentRecord> findBySeverityAndResolvedAtIsNull(String severity);
    List<IncidentRecord> findByResolvedAtIsNullOrderByDetectedAtDesc();
}
