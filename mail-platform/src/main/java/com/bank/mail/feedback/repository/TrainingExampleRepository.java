package com.bank.mail.feedback.repository;

import com.bank.mail.feedback.domain.TrainingExample;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TrainingExampleRepository extends JpaRepository<TrainingExample, UUID> {
    List<TrainingExample> findTop500ByOrderByCreatedAtDesc();
    boolean existsBySourceFeedbackId(UUID sourceFeedbackId);
}
