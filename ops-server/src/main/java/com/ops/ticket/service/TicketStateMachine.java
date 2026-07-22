package com.ops.ticket.service;

import com.ops.common.BizException;
import com.ops.ticket.model.TicketState;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

@Component
public class TicketStateMachine {
    private final Map<TicketState, Set<TicketState>> transitions = new EnumMap<>(TicketState.class);

    public TicketStateMachine() {
        transitions.put(TicketState.DRAFT, EnumSet.of(TicketState.PENDING_APPROVAL, TicketState.CANCELLED));
        transitions.put(TicketState.PENDING_APPROVAL, EnumSet.of(TicketState.APPROVED, TicketState.REJECTED, TicketState.CANCELLED));
        transitions.put(TicketState.REJECTED, EnumSet.of(TicketState.DRAFT));
        transitions.put(TicketState.APPROVED, EnumSet.of(TicketState.QUEUED, TicketState.CANCELLED));
        transitions.put(TicketState.QUEUED, EnumSet.of(TicketState.EXECUTING));
        transitions.put(TicketState.EXECUTING, EnumSet.of(TicketState.SUCCEEDED, TicketState.FAILED, TicketState.PARTIAL));
        transitions.put(TicketState.FAILED, EnumSet.of(TicketState.EXECUTING, TicketState.ROLLING_BACK, TicketState.CLOSED));
        transitions.put(TicketState.SUCCEEDED, EnumSet.of(TicketState.ROLLING_BACK, TicketState.CLOSED));
        transitions.put(TicketState.PARTIAL, EnumSet.of(TicketState.CLOSED, TicketState.ROLLING_BACK));
        transitions.put(TicketState.ROLLING_BACK, EnumSet.of(TicketState.ROLLED_BACK, TicketState.FAILED));
        transitions.put(TicketState.ROLLED_BACK, EnumSet.of(TicketState.CLOSED));
        transitions.put(TicketState.CANCELLED, EnumSet.noneOf(TicketState.class));
        transitions.put(TicketState.CLOSED, EnumSet.noneOf(TicketState.class));
    }

    public void assertTransition(TicketState from, TicketState to) {
        Set<TicketState> allowed = transitions.getOrDefault(from, EnumSet.noneOf(TicketState.class));
        if (!allowed.contains(to)) {
            throw new BizException("非法状态流转: " + from + " -> " + to);
        }
    }

    public boolean canTransition(TicketState from, TicketState to) {
        return transitions.getOrDefault(from, EnumSet.noneOf(TicketState.class)).contains(to);
    }
}
