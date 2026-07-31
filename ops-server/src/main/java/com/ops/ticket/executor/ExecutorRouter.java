package com.ops.ticket.executor;

import com.ops.adapter.AdapterResult;
import com.ops.common.BizException;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class ExecutorRouter {
    private final Map<ChangeType, ChangeExecutor> map = new EnumMap<>(ChangeType.class);

    public ExecutorRouter(List<ChangeExecutor> executors) {
        for (ChangeExecutor e : executors) {
            map.put(e.supportType(), e);
        }
    }

    public AdapterResult execute(ChangeTicket ticket) {
        ChangeExecutor executor = map.get(ticket.getChangeType());
        if (executor == null) {
            throw new BizException("无执行器: " + ticket.getChangeType());
        }
        return executor.execute(ticket);
    }
}
