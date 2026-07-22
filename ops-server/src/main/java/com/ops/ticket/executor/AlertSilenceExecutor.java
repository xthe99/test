package com.ops.ticket.executor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.AdapterResult;
import com.ops.alert.service.AlertService;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AlertSilenceExecutor implements ChangeExecutor {
    private final AlertService alertService;
    private final ObjectMapper objectMapper;

    @Override
    public ChangeType supportType() {
        return ChangeType.ALERT_SILENCE;
    }

    @Override
    public AdapterResult execute(ChangeTicket ticket) {
        try {
            JsonNode payload = objectMapper.readTree(ticket.getPayloadJson() == null ? "{}" : ticket.getPayloadJson());
            String serviceKey = payload.path("serviceKey").asText(ticket.getServiceKey());
            String matcher = payload.path("matcher").asText("*");
            String reason = payload.path("reason").asText("ticket-silence");
            long minutes = payload.path("minutes").asLong(30);
            var silence = alertService.createSilence(serviceKey, matcher, reason, minutes);
            return AdapterResult.ok(silence.getId(), objectMapper.writeValueAsString(silence));
        } catch (Exception e) {
            return AdapterResult.fail(e.getMessage(), false);
        }
    }
}
