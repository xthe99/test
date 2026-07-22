package com.ops.adapter.nacos;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.AdapterCredential;
import com.ops.adapter.AdapterCredentialStore;
import com.ops.adapter.AdapterHealth;
import com.ops.adapter.AdapterResult;
import com.ops.adapter.OpsAdapter;
import com.ops.common.EnvType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Nacos adapter: mode=mock (default) or mode=http with per-env credentials.
 */
@Component
@RequiredArgsConstructor
public class NacosAdapter implements OpsAdapter {
    private final ObjectMapper objectMapper;
    private final AdapterCredentialStore credentialStore;
    private final RestClient.Builder restClientBuilder;

    @Value("${ops.adapters.nacos.enabled:true}")
    private boolean enabled;

    @Value("${ops.adapters.nacos.mode:mock}")
    private String mode;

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
        if (!enabled) {
            return new AdapterHealth(name(), false, "disabled");
        }
        if (isHttp()) {
            boolean any = credentialStore.configuredEnvs("nacos").values().stream().anyMatch(Boolean::booleanValue);
            return new AdapterHealth(name(), any, any ? "http-mode" : "http-mode-no-cred");
        }
        return new AdapterHealth(name(), true, "mock-ready");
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
        if (isHttp()) {
            return getConfigHttp(env, namespace, group, dataId);
        }
        return configs.get(configKey(env, namespace, group, dataId));
    }

    public AdapterResult publish(EnvType env, String namespace, String group, String dataId,
                                 String content, String idempotencyKey) {
        return publish(env, namespace, group, dataId, content, idempotencyKey, 100, List.of());
    }

    public AdapterResult publish(EnvType env, String namespace, String group, String dataId,
                                 String content, String idempotencyKey, int grayPercent, List<String> grayIps) {
        if (idempotencyKey != null && idempotencyDone.contains(idempotencyKey)) {
            ConfigEntry existing = getConfig(env, namespace, group, dataId);
            return AdapterResult.ok(existing == null ? "dup" : String.valueOf(existing.version()),
                    toJson(existing));
        }
        if (isHttp()) {
            return publishHttp(env, namespace, group, dataId, content, idempotencyKey, grayPercent, grayIps);
        }
        ConfigEntry entry = putConfig(env, namespace, group, dataId, content);
        if (idempotencyKey != null) idempotencyDone.add(idempotencyKey);
        Map<String, Object> meta = new HashMap<>();
        meta.put("entry", entry);
        meta.put("grayPercent", grayPercent);
        meta.put("grayIps", grayIps == null ? List.of() : grayIps);
        meta.put("strategy", grayPercent < 100 || (grayIps != null && !grayIps.isEmpty()) ? "GRAY" : "FULL");
        return AdapterResult.ok(String.valueOf(entry.version()), toJson(meta));
    }

    public List<InstanceView> listInstances(EnvType env, String serviceName) {
        if (isHttp()) {
            return listInstancesHttp(env, serviceName);
        }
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
        if (isHttp()) {
            return setInstanceEnabledHttp(env, serviceName, ip, port, enabledFlag, idempotencyKey);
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

    private boolean isHttp() {
        return "http".equalsIgnoreCase(mode);
    }

    private ConfigEntry getConfigHttp(EnvType env, String namespace, String group, String dataId) {
        AdapterCredential cred = credentialStore.requireConfigured("nacos", env);
        try {
            String body = client(cred).get()
                    .uri(uriBuilder -> uriBuilder.path("/nacos/v1/cs/configs")
                            .queryParam("dataId", dataId)
                            .queryParam("group", group)
                            .queryParam("tenant", namespace)
                            .build())
                    .headers(h -> auth(h, cred))
                    .retrieve()
                    .body(String.class);
            long ver = versionSeq.incrementAndGet();
            return new ConfigEntry(env, namespace, group, dataId, body == null ? "" : body, ver, Instant.now());
        } catch (Exception e) {
            throw new IllegalStateException("Nacos getConfig failed @ " + env + ": " + e.getMessage(), e);
        }
    }

    private AdapterResult publishHttp(EnvType env, String namespace, String group, String dataId,
                                      String content, String idempotencyKey) {
        return publishHttp(env, namespace, group, dataId, content, idempotencyKey, 100, List.of());
    }

    private AdapterResult publishHttp(EnvType env, String namespace, String group, String dataId,
                                      String content, String idempotencyKey, int grayPercent, List<String> grayIps) {
        AdapterCredential cred = credentialStore.get("nacos", env);
        if (!cred.configured()) {
            return AdapterResult.fail("Nacos 凭证未配置: " + env, false);
        }
        try {
            String form = "dataId=" + encode(dataId) + "&group=" + encode(group)
                    + "&tenant=" + encode(namespace) + "&content=" + encode(content);
            if (grayPercent > 0 && grayPercent < 100) {
                form += "&type=gray&grayPercent=" + grayPercent;
            }
            if (grayIps != null && !grayIps.isEmpty()) {
                form += "&betaIps=" + encode(String.join(",", grayIps));
            }
            String resp = client(cred).post()
                    .uri("/nacos/v1/cs/configs")
                    .headers(h -> {
                        auth(h, cred);
                        h.set("Content-Type", "application/x-www-form-urlencoded");
                    })
                    .body(form)
                    .retrieve()
                    .body(String.class);
            if (idempotencyKey != null) idempotencyDone.add(idempotencyKey);
            long ver = versionSeq.incrementAndGet();
            return AdapterResult.ok(String.valueOf(ver),
                    "{\"result\":\"" + resp + "\",\"version\":" + ver + ",\"grayPercent\":" + grayPercent + "}");
        } catch (Exception e) {
            return AdapterResult.fail("Nacos publish failed: " + e.getMessage(), true);
        }
    }

    private List<InstanceView> listInstancesHttp(EnvType env, String serviceName) {
        AdapterCredential cred = credentialStore.requireConfigured("nacos", env);
        try {
            String json = client(cred).get()
                    .uri(uriBuilder -> uriBuilder.path("/nacos/v1/ns/instance/list")
                            .queryParam("serviceName", serviceName)
                            .queryParam("namespaceId", cred.getNamespace())
                            .build())
                    .headers(h -> auth(h, cred))
                    .retrieve()
                    .body(String.class);
            JsonNode root = objectMapper.readTree(json == null ? "{}" : json);
            List<InstanceView> list = new ArrayList<>();
            for (JsonNode host : root.path("hosts")) {
                list.add(new InstanceView(
                        host.path("ip").asText(),
                        host.path("port").asInt(),
                        host.path("healthy").asBoolean(true),
                        Map.of("env", env.name().toLowerCase())
                ));
            }
            return list;
        } catch (Exception e) {
            throw new IllegalStateException("Nacos listInstances failed @ " + env + ": " + e.getMessage(), e);
        }
    }

    private AdapterResult setInstanceEnabledHttp(EnvType env, String serviceName, String ip, int port,
                                                 boolean enabledFlag, String idempotencyKey) {
        AdapterCredential cred = credentialStore.get("nacos", env);
        if (!cred.configured()) {
            return AdapterResult.fail("Nacos 凭证未配置: " + env, false);
        }
        try {
            client(cred).put()
                    .uri(uriBuilder -> uriBuilder.path("/nacos/v1/ns/instance")
                            .queryParam("serviceName", serviceName)
                            .queryParam("ip", ip)
                            .queryParam("port", port)
                            .queryParam("enabled", enabledFlag)
                            .queryParam("namespaceId", cred.getNamespace())
                            .build())
                    .headers(h -> auth(h, cred))
                    .retrieve()
                    .toBodilessEntity();
            if (idempotencyKey != null) idempotencyDone.add(idempotencyKey);
            return AdapterResult.ok(ip + ":" + port, "{\"enabled\":" + enabledFlag + "}");
        } catch (Exception e) {
            return AdapterResult.fail("Nacos instance update failed: " + e.getMessage(), true);
        }
    }

    private RestClient client(AdapterCredential cred) {
        return restClientBuilder.baseUrl(cred.getBaseUrl()).build();
    }

    private void auth(org.springframework.http.HttpHeaders h, AdapterCredential cred) {
        if (cred.getToken() != null && !cred.getToken().isBlank()) {
            h.setBearerAuth(cred.getToken());
        } else if (cred.getUsername() != null && !cred.getUsername().isBlank()) {
            h.setBasicAuth(cred.getUsername(), cred.getPassword() == null ? "" : cred.getPassword());
        }
    }

    private String encode(String v) {
        return java.net.URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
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
