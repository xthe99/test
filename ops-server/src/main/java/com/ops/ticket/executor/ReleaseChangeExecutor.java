package com.ops.ticket.executor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.AdapterResult;
import com.ops.adapter.argocd.ArgoCdAdapter;
import com.ops.adapter.prometheus.PrometheusAdapter;
import com.ops.cmdb.model.BindingType;
import com.ops.cmdb.model.ServiceBinding;
import com.ops.cmdb.service.CmdbService;
import com.ops.common.BizException;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class ReleaseChangeExecutor implements ChangeExecutor {
    private final ArgoCdAdapter argoCdAdapter;
    private final CmdbService cmdbService;
    private final PrometheusAdapter prometheusAdapter;
    private final ObjectMapper objectMapper;

    @Override
    public ChangeType supportType() {
        return ChangeType.RELEASE;
    }

    @Override
    public AdapterResult execute(ChangeTicket ticket) {
        cmdbService.requireBinding(ticket.getServiceId(), ticket.getEnv(), BindingType.ARGO_APP);
        try {
            JsonNode payload = objectMapper.readTree(ticket.getPayloadJson());
            boolean rollback = payload.path("rollback").asBoolean(false);
            String revision = payload.path("revision").asText("");
            String previousRevision = payload.path("previousRevision").asText("previous");
            String appName = resolveAppName(ticket);
            AdapterResult result = rollback
                    ? argoCdAdapter.rollback(ticket.getEnv(), appName, previousRevision, ticket.getIdempotencyKey())
                    : argoCdAdapter.sync(ticket.getEnv(), appName, revision, ticket.getIdempotencyKey());
            if (!result.isSuccess()) {
                return result;
            }
            // release guardrail: basic SLI gate
            Map<String, Object> sli = prometheusAdapter.serviceSli(ticket.getServiceKey());
            double errorRate = ((Number) sli.getOrDefault("errorRate", 0)).doubleValue();
            double p99 = ((Number) sli.getOrDefault("p99Ms", 0)).doubleValue();
            boolean failGuard = payload.path("force").asBoolean(false) ? false
                    : (errorRate > 5.0 || p99 > 2000);
            if (failGuard) {
                argoCdAdapter.rollback(ticket.getEnv(), appName, previousRevision, ticket.getIdempotencyKey() + ":auto-rollback");
                return AdapterResult.fail("发布护栏失败 errorRate=" + errorRate + " p99=" + p99 + "，已触发回滚", false);
            }
            return result;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            return AdapterResult.fail(e.getMessage(), true);
        }
    }

    private String resolveAppName(ChangeTicket ticket) throws Exception {
        List<ServiceBinding> bindings = cmdbService.listBindings(ticket.getServiceId());
        ServiceBinding binding = bindings.stream()
                .filter(b -> b.getEnv() == ticket.getEnv() && b.getBindingType() == BindingType.ARGO_APP)
                .findFirst()
                .orElseThrow(() -> new BizException("缺少 ARGO_APP Binding"));
        return objectMapper.readTree(binding.getRefJson()).path("appName").asText(ticket.getServiceKey());
    }
}
