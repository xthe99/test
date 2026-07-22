package com.ops.ticket.executor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.AdapterResult;
import com.ops.adapter.nacos.NacosAdapter;
import com.ops.cmdb.model.BindingType;
import com.ops.cmdb.service.CmdbService;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DiscoveryChangeExecutor implements ChangeExecutor {
    private final NacosAdapter nacosAdapter;
    private final CmdbService cmdbService;
    private final ObjectMapper objectMapper;

    @Override
    public ChangeType supportType() {
        return ChangeType.DISCOVERY_OP;
    }

    @Override
    public AdapterResult execute(ChangeTicket ticket) {
        cmdbService.requireBinding(ticket.getServiceId(), ticket.getEnv(), BindingType.NACOS_NAMING);
        try {
            JsonNode payload = objectMapper.readTree(ticket.getPayloadJson());
            String ip = payload.path("ip").asText();
            int port = payload.path("port").asInt();
            boolean enabled = payload.path("enabled").asBoolean(true);
            return nacosAdapter.setInstanceEnabled(ticket.getEnv(), ticket.getServiceKey(), ip, port, enabled, ticket.getIdempotencyKey());
        } catch (Exception e) {
            return AdapterResult.fail(e.getMessage(), true);
        }
    }
}
