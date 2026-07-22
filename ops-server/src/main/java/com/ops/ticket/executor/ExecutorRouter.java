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
        ChangeExecutor placeholder = new ChangeExecutor() {
            @Override
            public ChangeType supportType() {
                return ChangeType.RELEASE;
            }

            @Override
            public AdapterResult execute(ChangeTicket ticket) {
                return AdapterResult.ok("pending-p1", "{\"message\":\"P1 feature: " + ticket.getChangeType() + "\"}");
            }
        };
        map.putIfAbsent(ChangeType.RELEASE, placeholder);
        map.putIfAbsent(ChangeType.ALERT_SILENCE, placeholder);
        map.putIfAbsent(ChangeType.ALERT_RULE, placeholder);
    }

    public AdapterResult execute(ChangeTicket ticket) {
        ChangeExecutor executor = map.get(ticket.getChangeType());
        if (executor == null) {
            throw new BizException("无执行器: " + ticket.getChangeType());
        }
        return executor.execute(ticket);
    }
}
