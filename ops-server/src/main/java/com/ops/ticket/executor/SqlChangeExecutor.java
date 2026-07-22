package com.ops.ticket.executor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.AdapterResult;
import com.ops.adapter.bytebase.BytebaseAdapter;
import com.ops.cmdb.model.BindingType;
import com.ops.cmdb.service.CmdbService;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SqlChangeExecutor implements ChangeExecutor {
    private final BytebaseAdapter bytebaseAdapter;
    private final CmdbService cmdbService;
    private final ObjectMapper objectMapper;

    @Override
    public ChangeType supportType() {
        return ChangeType.SQL;
    }

    @Override
    public AdapterResult execute(ChangeTicket ticket) {
        cmdbService.requireBinding(ticket.getServiceId(), ticket.getEnv(), BindingType.BYTEBASE_DB);
        try {
            JsonNode payload = objectMapper.readTree(ticket.getPayloadJson());
            String sql = payload.path("sql").asText("");
            return bytebaseAdapter.execute(ticket.getEnv(), sql, ticket.getIdempotencyKey());
        } catch (Exception e) {
            return AdapterResult.fail(e.getMessage(), true);
        }
    }
}
