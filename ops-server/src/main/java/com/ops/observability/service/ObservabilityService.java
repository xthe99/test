package com.ops.observability.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.prometheus.PrometheusAdapter;
import com.ops.cmdb.model.BindingType;
import com.ops.cmdb.model.OpsService;
import com.ops.cmdb.model.ServiceBinding;
import com.ops.cmdb.service.CmdbService;
import com.ops.common.EnvType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ObservabilityService {
    private final CmdbService cmdbService;
    private final PrometheusAdapter prometheusAdapter;
    private final ObjectMapper objectMapper;

    @Value("${ops.observability.grafana-base:https://grafana.example}")
    private String grafanaBase;
    @Value("${ops.observability.trace-base:https://skywalking.example}")
    private String traceBase;
    @Value("${ops.observability.log-base:https://loki.example}")
    private String logBase;

    public Map<String, Object> deepLinks(String serviceId, EnvType env) throws Exception {
        OpsService service = cmdbService.get(serviceId);
        Map<String, Object> links = new HashMap<>();
        String grafanaUrl = grafanaBase + "/d/" + service.getServiceKey() + "?var-env=" + env.name();
        for (ServiceBinding b : cmdbService.listBindings(serviceId)) {
            if (b.getEnv() == env && b.getBindingType() == BindingType.GRAFANA_UID) {
                JsonNode ref = objectMapper.readTree(b.getRefJson());
                if (ref.hasNonNull("url")) {
                    grafanaUrl = ref.get("url").asText();
                } else if (ref.hasNonNull("uid")) {
                    grafanaUrl = grafanaBase + "/d/" + ref.get("uid").asText() + "?var-env=" + env.name();
                }
            }
        }
        String q = URLEncoder.encode(service.getServiceKey(), StandardCharsets.UTF_8);
        links.put("grafana", grafanaUrl);
        links.put("trace", traceBase + "/trace?service=" + q + "&env=" + env.name());
        links.put("logs", logBase + "/explore?service=" + q + "&env=" + env.name());
        links.put("sli", prometheusAdapter.serviceSli(service.getServiceKey()));
        return links;
    }
}
