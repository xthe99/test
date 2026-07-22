package com.ops.ticket;

import com.ops.common.BizException;
import com.ops.ticket.model.TicketState;
import com.ops.ticket.service.TicketStateMachine;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TicketStateMachineTest {
    private final TicketStateMachine sm = new TicketStateMachine();

    @Test
    void happyPath() {
        assertTrue(sm.canTransition(TicketState.DRAFT, TicketState.PENDING_APPROVAL));
        assertTrue(sm.canTransition(TicketState.PENDING_APPROVAL, TicketState.APPROVED));
        assertTrue(sm.canTransition(TicketState.APPROVED, TicketState.QUEUED));
        assertTrue(sm.canTransition(TicketState.QUEUED, TicketState.EXECUTING));
        assertTrue(sm.canTransition(TicketState.EXECUTING, TicketState.SUCCEEDED));
        assertTrue(sm.canTransition(TicketState.SUCCEEDED, TicketState.CLOSED));
    }

    @Test
    void illegalTransitionThrows() {
        assertThrows(BizException.class, () -> sm.assertTransition(TicketState.DRAFT, TicketState.SUCCEEDED));
    }
}
