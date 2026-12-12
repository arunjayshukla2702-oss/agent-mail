package com.bank.mail.tracker.service;

import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketMessage;
import com.bank.mail.ticket.repository.TicketMessageRepository;
import com.bank.mail.ticket.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.UUID;

/**
 * DPDP right-to-erasure (§16.3). Purges customer content from a ticket — message
 * bodies, the (encrypted) email + its blind index, the masked name and extracted
 * entities — while keeping the append-only audit trail as metadata-only (ticket id,
 * dates, action types). The ticket shell is retained for regulatory disclosure.
 */
@Service
public class ErasureService {

    private static final String ERASED = "[ERASED]";

    private final TicketRepository ticketRepo;
    private final TicketMessageRepository messageRepo;
    private final AuditService auditService;

    public ErasureService(TicketRepository ticketRepo, TicketMessageRepository messageRepo,
                          AuditService auditService) {
        this.ticketRepo = ticketRepo;
        this.messageRepo = messageRepo;
        this.auditService = auditService;
    }

    @Transactional
    public void erase(UUID ticketId, UUID requestedBy) {
        Ticket ticket = ticketRepo.findById(ticketId).orElseThrow();
        String number = ticket.getTicketNumber();

        for (TicketMessage m : messageRepo.findByTicketIdOrderByCreatedAtAsc(ticketId)) {
            m.setBodyRedacted(ERASED);
            m.setBodyHash(null);
            m.setAttachmentsMeta(null);
            messageRepo.save(m);
        }

        ticket.setCustomerEmail(null);
        ticket.setCustomerEmailIdx(null);
        ticket.setCustomerNameMasked(ERASED);
        ticket.setEntities(null);
        ticketRepo.save(ticket);

        // Audit keeps metadata only — no PII (§16.3).
        auditService.record(requestedBy, "user", "RIGHT_TO_ERASURE", "ticket", ticketId.toString(),
                Map.of("ticketNumber", number));
    }
}
