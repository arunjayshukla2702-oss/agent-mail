package com.bank.mail.rag.knowledge;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface KnowledgeDocumentRepository extends JpaRepository<KnowledgeDocument, UUID> {
    List<KnowledgeDocument> findTop500ByOrderByCreatedAtDesc();
    List<KnowledgeDocument> findByStatusOrderByCreatedAtDesc(String status);
}
