package com.bank.mail.ticket.repository;

import com.bank.mail.ticket.domain.TicketMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TicketMessageRepository extends JpaRepository<TicketMessage, UUID> {

    List<TicketMessage> findByTicketIdOrderByCreatedAtAsc(UUID ticketId);

    List<TicketMessage> findByTicketIdAndAiDraftTrueOrderByCreatedAtDesc(UUID ticketId);
}
