package com.bank.mail.ticket.api;

import com.bank.mail.pii.masker.PiiMasker;
import com.bank.mail.ticket.api.dto.MessageView;
import com.bank.mail.ticket.api.dto.TicketView;
import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketMessage;
import org.springframework.stereotype.Component;

/** Entity → UI-projection mapping, applying display-level PII masking (§16.1). */
@Component
public class TicketMapper {

    private final PiiMasker masker;

    public TicketMapper(PiiMasker masker) {
        this.masker = masker;
    }

    public TicketView toView(Ticket t) {
        return new TicketView(
                t.getId().toString(),
                t.getTicketNumber(),
                t.getConversationId(),
                t.getCustomerNameMasked(),
                masker.maskEmail(t.getCustomerEmail()),
                t.getCategoryCode(),
                t.getSubCategoryCode(),
                t.getPriority() == null ? null : t.getPriority().name(),
                t.getLanguage(),
                t.getSentiment(),
                t.getStatus() == null ? null : t.getStatus().name(),
                t.getAssignedLevel() == null ? null : t.getAssignedLevel().name(),
                t.getOperationMode() == null ? null : t.getOperationMode().name(),
                t.getConfidence() == null ? null : t.getConfidence().doubleValue(),
                t.getReopenCount(),
                t.getEntities(),
                t.getOpenedAt(),
                t.getSlaDueAt(),
                t.isSlaBreached());
    }

    public MessageView toView(TicketMessage m) {
        return new MessageView(
                m.getId().toString(),
                m.getDirection().name(),
                m.getSenderType().name(),
                m.getBodyRedacted(),
                m.isAiDraft(),
                m.isInternalNote(),
                m.getSentAt(),
                m.getCreatedAt());
    }
}
