package com.bank.mail.ticket;

import com.bank.mail.shared.exception.BusinessException;
import com.bank.mail.ticket.domain.TicketStatus;
import com.bank.mail.ticket.statemachine.TicketStateMachine;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TicketStateMachineTest {

    private final TicketStateMachine sm = new TicketStateMachine();

    @Test
    void allowsValidLifecycle() {
        assertThat(sm.canTransition(TicketStatus.NEW, TicketStatus.IN_PROGRESS)).isTrue();
        assertThat(sm.canTransition(TicketStatus.IN_PROGRESS, TicketStatus.PENDING_SEND)).isTrue();
        assertThat(sm.canTransition(TicketStatus.PENDING_SEND, TicketStatus.RESOLVED)).isTrue();
        assertThat(sm.canTransition(TicketStatus.RESOLVED, TicketStatus.CLOSED)).isTrue();
        assertThat(sm.canTransition(TicketStatus.CLOSED, TicketStatus.REOPENED)).isTrue();
        assertThat(sm.canTransition(TicketStatus.REOPENED, TicketStatus.IN_PROGRESS)).isTrue();
    }

    @Test
    void undoReturnsPendingSendToInProgress() {
        assertThat(sm.canTransition(TicketStatus.PENDING_SEND, TicketStatus.IN_PROGRESS)).isTrue();
    }

    @Test
    void twoEyeRejectReturnsToInProgress() {
        assertThat(sm.canTransition(TicketStatus.PENDING_SECOND_APPROVAL, TicketStatus.IN_PROGRESS)).isTrue();
        assertThat(sm.canTransition(TicketStatus.PENDING_SECOND_APPROVAL, TicketStatus.PENDING_SEND)).isTrue();
    }

    @Test
    void rejectsIllegalTransition() {
        assertThat(sm.canTransition(TicketStatus.CLOSED, TicketStatus.PENDING_SEND)).isFalse();
        assertThatThrownBy(() -> sm.assertTransition(TicketStatus.NEW, TicketStatus.CLOSED))
                .isInstanceOf(BusinessException.class);
    }
}
