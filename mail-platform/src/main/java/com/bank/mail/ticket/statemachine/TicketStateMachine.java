package com.bank.mail.ticket.statemachine;

import com.bank.mail.shared.exception.BusinessException;
import com.bank.mail.ticket.domain.TicketStatus;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Encodes the legal ticket transitions (§6.2). Any transition not in the table is
 * rejected — the state machine is the single guard against illegal lifecycle moves.
 */
@Component
public class TicketStateMachine {

    private static final Map<TicketStatus, Set<TicketStatus>> ALLOWED = new EnumMap<>(TicketStatus.class);

    static {
        ALLOWED.put(TicketStatus.NEW, EnumSet.of(TicketStatus.OPEN, TicketStatus.IN_PROGRESS));
        ALLOWED.put(TicketStatus.OPEN, EnumSet.of(TicketStatus.IN_PROGRESS, TicketStatus.ESCALATED, TicketStatus.RESOLVED));
        ALLOWED.put(TicketStatus.IN_PROGRESS, EnumSet.of(TicketStatus.ESCALATED, TicketStatus.PENDING_SECOND_APPROVAL,
                TicketStatus.PENDING_SEND, TicketStatus.RESOLVED));
        ALLOWED.put(TicketStatus.ESCALATED, EnumSet.of(TicketStatus.IN_PROGRESS, TicketStatus.PENDING_SECOND_APPROVAL,
                TicketStatus.PENDING_SEND, TicketStatus.RESOLVED));
        ALLOWED.put(TicketStatus.PENDING_SECOND_APPROVAL, EnumSet.of(TicketStatus.PENDING_SEND, TicketStatus.IN_PROGRESS));
        ALLOWED.put(TicketStatus.PENDING_SEND, EnumSet.of(TicketStatus.RESOLVED, TicketStatus.IN_PROGRESS));
        ALLOWED.put(TicketStatus.RESOLVED, EnumSet.of(TicketStatus.CLOSED, TicketStatus.REOPENED));
        ALLOWED.put(TicketStatus.CLOSED, EnumSet.of(TicketStatus.REOPENED));
        ALLOWED.put(TicketStatus.REOPENED, EnumSet.of(TicketStatus.IN_PROGRESS));
    }

    public boolean canTransition(TicketStatus from, TicketStatus to) {
        return from == to || ALLOWED.getOrDefault(from, EnumSet.noneOf(TicketStatus.class)).contains(to);
    }

    public void assertTransition(TicketStatus from, TicketStatus to) {
        if (!canTransition(from, to)) {
            throw new BusinessException("Illegal ticket transition: " + from + " -> " + to);
        }
    }
}
