package com.ops.ticket.executor;

import com.ops.adapter.AdapterResult;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;

public interface ChangeExecutor {
    ChangeType supportType();
    AdapterResult execute(ChangeTicket ticket);
}
