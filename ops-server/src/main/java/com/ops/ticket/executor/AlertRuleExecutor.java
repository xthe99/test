package com.ops.ticket.executor;

import com.ops.adapter.AdapterResult;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;
import org.springframework.stereotype.Component;

/**
 * ALERT_RULE 首期以规则仓库深链为主，执行器仅回写占位结果，避免假成功写外部系统。
 */
@Component
public class AlertRuleExecutor implements ChangeExecutor {
    @Override
    public ChangeType supportType() {
        return ChangeType.ALERT_RULE;
    }

    @Override
    public AdapterResult execute(ChangeTicket ticket) {
        return AdapterResult.ok(
                "alert-rule-deeplink",
                "{\"message\":\"规则变更请走规则仓库/AM 深链，Portal 仅记录工单\"}");
    }
}
