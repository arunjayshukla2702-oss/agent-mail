package com.bank.mail.generation.repository;

import com.bank.mail.generation.domain.PromptTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PromptTemplateRepository extends JpaRepository<PromptTemplate, String> {

    Optional<PromptTemplate> findFirstByCategoryCodeAndActiveTrueOrderByCreatedAtDesc(String categoryCode);

    List<PromptTemplate> findByActiveTrue();
}
