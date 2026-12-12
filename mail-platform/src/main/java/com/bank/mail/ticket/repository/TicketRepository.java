package com.bank.mail.ticket.repository;

import com.bank.mail.ticket.domain.Ticket;
import com.bank.mail.ticket.domain.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketRepository extends JpaRepository<Ticket, UUID>, JpaSpecificationExecutor<Ticket> {

    @Query("select distinct t.language from Ticket t where t.language is not null order by t.language")
    List<String> distinctLanguages();

    Optional<Ticket> findByTicketNumber(String ticketNumber);

    /** Thread matching (§5.3) over the encrypted email's blind index (§16.1) — newest first. */
    List<Ticket> findByCustomerEmailIdxAndConversationIdOrderByOpenedAtDesc(String customerEmailIdx, String conversationId);

    List<Ticket> findTop200ByStatusOrderByOpenedAtDesc(TicketStatus status);

    List<Ticket> findTop200ByOrderByOpenedAtDesc();

    @Query("select count(t) from Ticket t where t.categoryCode = :cat")
    long countByCategory(@Param("cat") String categoryCode);

    long countByStatus(TicketStatus status);

    @Query("select t.categoryCode as category, count(t) as cnt from Ticket t group by t.categoryCode order by count(t) desc")
    List<CategoryCount> countGroupedByCategory();

    interface CategoryCount {
        String getCategory();
        long getCnt();
    }
}
