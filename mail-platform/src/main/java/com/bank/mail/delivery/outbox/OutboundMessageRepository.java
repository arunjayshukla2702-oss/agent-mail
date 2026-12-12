package com.bank.mail.delivery.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboundMessageRepository extends JpaRepository<OutboundMessage, UUID> {

    @Query("select o from OutboundMessage o where o.status = 'PENDING' and o.sendAfter <= :now order by o.sendAfter asc")
    List<OutboundMessage> findDue(@Param("now") Instant now, org.springframework.data.domain.Pageable page);

    /** Atomically claim a due row for one worker (SENDING). @return rows updated (0 or 1). */
    @Modifying
    @Query("update OutboundMessage o set o.status = 'SENDING', o.attempts = o.attempts + 1 "
            + "where o.id = :id and o.status = 'PENDING'")
    int claim(@Param("id") UUID id);

    /** Cancel a pending send by undo token (durable undo). @return rows updated. */
    @Modifying
    @Query("update OutboundMessage o set o.status = 'CANCELLED' where o.undoToken = :token and o.status = 'PENDING'")
    int cancelByUndoToken(@Param("token") String undoToken);

    long countByStatus(String status);
}
