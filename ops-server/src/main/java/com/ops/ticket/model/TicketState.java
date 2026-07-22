package com.ops.ticket.model;

public enum TicketState {
    DRAFT,
    PENDING_APPROVAL,
    APPROVED,
    REJECTED,
    QUEUED,
    EXECUTING,
    SUCCEEDED,
    FAILED,
    PARTIAL,
    ROLLING_BACK,
    ROLLED_BACK,
    CANCELLED,
    CLOSED
}
