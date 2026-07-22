package com.ops.adapter.prometheus;

import com.ops.adapter.AdapterHealth;
import com.ops.adapter.OpsAdapter;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class PrometheusAdapter implements OpsAdapter {
    @Override
    public String name() {
        return "prometheus";
    }

    @Override
    public AdapterHealth health() {
        return new AdapterHealth(name(), true, "mock-sli");
    }

    public Map<String, Object> serviceSli(String serviceKey) {
        return Map.of(
                "serviceKey", serviceKey,
                "errorRate", 0.12,
                "p99Ms", 180,
                "qps", 320
        );
    }
}
