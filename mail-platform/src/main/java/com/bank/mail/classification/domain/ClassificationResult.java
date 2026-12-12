package com.bank.mail.classification.domain;

import com.bank.mail.ticket.domain.Priority;

import java.util.Map;

/**
 * Classification output (§3.3): category/sub-category/priority/language/sentiment,
 * extracted entities, suggested action, calibrated confidence and the id of the
 * generation_record that produced it (for audit linkage).
 */
public record ClassificationResult(
        String categoryCode,
        String subCategoryCode,
        Priority priority,
        String language,
        String sentiment,
        double confidence,
        Map<String, Object> entities,
        String suggestedAction,
        String reasoning,
        java.util.UUID generationId) {
}
