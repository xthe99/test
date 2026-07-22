package com.ops.adapter.nacos;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.AdapterHealth;
import com.ops.adapter.AdapterResult;
import com.ops.adapter.OpsAdapter;
import com.ops.common.EnvType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory / mock Nacos adapter for local demo.
 * Replace HTTP calls with real Nacos OpenAPI when endpoints are configured.
 */
@Component
@RequiredArgsConstructor
public class NacosAdapter implements OpsAdapter {
    private final ObjectMapper objectMapper;

    @Value("${ops.adapters.nacos.enabled:true}")
    private boolean enabled;

    private final Map<String, ConfigEntry> configs = new ConcurrentHashMap<>();
    private final Map<String, List<InstanceView>> instances = new ConcurrentHashMap<>();
    private final AtomicLong versionSeq = new AtomicLong(1000);
    private final Set<String> idempotencyDone = ConcurrentHashMap.newKeySet();

    @Override
    public String name() {
        return "nacos";
    }

    @Override
    public AdapterHealth health() {
        return new AdapterHealth(name(), enabled, enabled ? "mock-ready" : "disabled");
    }

    public synchronized void seedDemoData() {
        putConfig(EnvType.DEV, "amp", "DEFAULT_GROUP", "amp-merchant.yaml", "server:\n  port: 8081\napp:\n  name: amp-merchant\n");
        putConfig(EnvType.PROD, "amp", "DEFAULT_GROUP", "amp-merchant.yaml", "server:\n  port: 8081\napp:\n  name: amp-merchant\nfeature:\n  promo: false\n");
        putConfig(EnvType.DEV, "amp", "DEFAULT_GROUP", "amp-gateway.yaml", "server:\n  port: 8080\n");
        instances.put(key(EnvType.DEV, "amp-merchant"), List.of(
                new InstanceView("10.0.1.11", 8081, true, Map.of("env", "dev")),
                new InstanceView("10.0.1.12", 8081, true, Map.of("env", "dev"))
        ));
        instances.put(key(EnvType.PROD, "amp-merchant"), List.of(
                new InstanceView("10.1.1.11", 8081, true, Map.of("env", "prod")),
                new InstanceView("10.1.1.12", 8081, true, Map.of("env", "prod")),
                new InstanceView("10.1.1.13", 8081, false, Map.of("env", "prod"))
        ));
        instances.put(key(EnvType.DEV, "amp-gateway"), List.of(
                new InstanceView("10.0.2.11", 8080, true, Map.of("env", "dev"))
        ));
    }

    public ConfigEntry getConfig(EnvType env, String namespace, String group, String dataId) {
        return configs.get(configKey(env, namespace, group, dataId));
    }

    public AdapterResult publish(EnvType env, String namespace, String group, String dataId,
                                 String content, String idempotencyKey) {
        if (idempotencyKey != null && idempotencyDone.contains(idempotencyKey)) {
            ConfigEntry existing = configs.get(configKey(env, namespace, group, dataId));
            return AdapterResult.ok(existing == null ? "dup" : String.valueOf(existing.version()),
                    toJson(existing));
        }
        ConfigEntry entry = putConfig(env, namespace, group, dataId, content);
        if (idempotencyKey != null) idempotencyDone.add(idempotencyKey);
        return AdapterResult.ok(String.valueOf(entry.version()), toJson(entry));
    }

    public List<InstanceView> listInstances(EnvType env, String serviceName) {
        return instances.getOrDefault(key(env, serviceName), List.of());
    }

    public List<Map<String, Object>> listServices(EnvType env) {
        Set<String> names = new LinkedHashSet<>();
        for (String k : instances.keySet()) {
            if (k.startsWith(env.name() + "|")) {
                names.add(k.substring(env.name().length() + 1));
            }
        }
        for (String k : configs.keySet()) {
            if (k.startsWith(env.name() + "|") && k.endsWith(".yaml")) {
                String[] parts = k.split("\\|");
                if (parts.length >= 4) {
                    names.add(parts[3].replace(".yaml", ""));
                }
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (String n : names) {
            result.add(Map.of("serviceName", n, "env", env.name(), "instanceCount", listInstances(env, n).size()));
        }
        return result;
    }

    public AdapterResult setInstanceEnabled(EnvType env, String serviceName, String ip, int port,
                                            boolean enabledFlag, String idempotencyKey) {
        if (idempotencyKey != null && idempotencyDone.contains(idempotencyKey)) {
            return AdapterResult.ok("dup", "{\"idempotent\":true}");
        }
        String k = key(env, serviceName);
        List<InstanceView> list = new ArrayList<>(instances.getOrDefault(k, List.of()));
        boolean found = false;
        List<InstanceView> updated = new ArrayList<>();
        for (InstanceView iv : list) {
            if (iv.ip().equals(ip) && iv.port() == port) {
                updated.add(new InstanceView(iv.ip(), iv.port(), enabledFlag, iv.metadata()));
                found = true;
            } else {
                updated.add(iv);
            }
        }
        if (!found) {
            return AdapterResult.fail("instance not found", false);
        }
        instances.put(k, updated);
        if (idempotencyKey != null) idempotencyDone.add(idempotencyKey);
        return AdapterResult.ok(ip + ":" + port, toJson(updated));
    }

    private ConfigEntry putConfig(EnvType env, String namespace, String group, String dataId, String content) {
        long ver = versionSeq.incrementAndGet();
        ConfigEntry entry = new ConfigEntry(env, namespace, group, dataId, content, ver, Instant.now());
        configs.put(configKey(env, namespace, group, dataId), entry);
        return entry;
    }

    private String configKey(EnvType env, String namespace, String group, String dataId) {
        return env.name() + "|" + namespace + "|" + group + "|" + dataId;
    }

    private String key(EnvType env, String serviceName) {
        return env.name() + "|" + serviceName;
    }

    private String toJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }

    public record ConfigEntry(EnvType env, String namespace, String group, String dataId,
                              String content, long version, Instant updatedAt) {}

    public record InstanceView(String ip, int port, boolean healthy, Map<String, String> metadata) {}
}
