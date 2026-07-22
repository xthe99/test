package com.ops.ticket.executor;

import com.ops.adapter.AdapterResult;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;

/** Not a Spring bean — used only as documentation placeholder. */
public class NoopChangeExecutor implements ChangeExecutor {
    @Override
    public ChangeType supportType() {
        return ChangeType.RELEASE;
    }

    @Override
    public AdapterResult execute(ChangeTicket ticket) {
        return AdapterResult.ok("noop", "{\"message\":\"P1 feature placeholder\"}");
    }
}
