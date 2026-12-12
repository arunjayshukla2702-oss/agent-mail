package com.bank.mail.tracker.repository;

import com.bank.mail.tracker.domain.FeedbackRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface FeedbackRecordRepository extends JpaRepository<FeedbackRecord, UUID> {
    List<FeedbackRecord> findByUsedInTrainingAtIsNull();
}
