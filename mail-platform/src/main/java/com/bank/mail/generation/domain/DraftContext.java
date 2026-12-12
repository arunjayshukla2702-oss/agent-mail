package com.bank.mail.generation.domain;

import com.bank.mail.classification.domain.ClassificationResult;
import com.bank.mail.ticket.domain.Priority;
import com.bank.mail.ticket.domain.Ticket;

import java.util.Map;

/**
 * The classification-derived context a draft is generated from — decoupled from a
 * persisted {@link Ticket} so generation can run BEFORE the ticket is committed
 * (§B fix: no LLM call inside a DB transaction, no partial-ticket on failure).
 */
public record DraftContext(
        String categoryCode,
        String subCategoryCode,
        Priority priority,
        String language,
        String sentiment,
        Double confidence,
        Map<String, Object> entities) {

    public static DraftContext from(ClassificationResult cls) {
        return new DraftContext(cls.categoryCode(), cls.subCategoryCode(), cls.priority(),
                cls.language(), cls.sentiment(), cls.confidence(), cls.entities());
    }

    public static DraftContext from(Ticket t) {
        return new DraftContext(t.getCategoryCode(), t.getSubCategoryCode(), t.getPriority(),
                t.getLanguage(), t.getSentiment(),
                t.getConfidence() == null ? null : t.getConfidence().doubleValue(), t.getEntities());
    }
}
