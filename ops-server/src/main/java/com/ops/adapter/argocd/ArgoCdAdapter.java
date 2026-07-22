package com.ops.adapter.argocd;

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

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class ArgoCdAdapter implements OpsAdapter {
    private final ObjectMapper objectMapper;
    private final AdapterCredentialStore credentialStore;
    private final RestClient.Builder restClientBuilder;

    @Value("${ops.adapters.argocd.mode:mock}")
    private String mode;

    private final Map<String, ReleaseRecord> releases = new ConcurrentHashMap<>();
    private final Set<String> idempotencyDone = ConcurrentHashMap.newKeySet();

    @Override
    public String name() {
        return "argocd";
    }

    @Override
    public AdapterHealth health() {
        boolean http = "http".equalsIgnoreCase(mode);
        if (!http) {
            return new AdapterHealth(name(), true, "mock-ready");
        }
        AdapterCredential cred = credentialStore.get("argocd", EnvType.PROD);
        return new AdapterHealth(name(), cred.configured(), cred.configured() ? cred.getBaseUrl() : "http-mode-no-cred");
    }

    public AdapterResult sync(EnvType env, String appName, String revision, String idempotencyKey) {
        return sync(env, appName, revision, idempotencyKey, "ROLLING", 100);
    }

    public AdapterResult sync(EnvType env, String appName, String revision, String idempotencyKey,
                              String strategy, int canaryPercent) {
        if (idempotencyKey != null && idempotencyDone.contains(idempotencyKey)) {
            ReleaseRecord existing = releases.get(appName + "|" + env);
            return AdapterResult.ok(existing == null ? "dup" : existing.syncId(), "{\"idempotent\":true}");
        }
        if ("http".equalsIgnoreCase(mode)) {
            return syncHttp(env, appName, revision, idempotencyKey);
        }
        String syncId = "sync-" + UUID.randomUUID();
        String health = "CANARY".equalsIgnoreCase(strategy) ? "Progressing" : "Healthy";
        ReleaseRecord rec = new ReleaseRecord(appName, env, revision, syncId, health, System.currentTimeMillis());
        releases.put(appName + "|" + env, rec);
        if (idempotencyKey != null) idempotencyDone.add(idempotencyKey);
        try {
            Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("record", rec);
            body.put("strategy", strategy == null ? "ROLLING" : strategy);
            body.put("canaryPercent", canaryPercent);
            return AdapterResult.ok(syncId, objectMapper.writeValueAsString(body));
        } catch (Exception e) {
            return AdapterResult.fail(e.getMessage(), true);
        }
    }

    public AdapterResult rollback(EnvType env, String appName, String previousRevision, String idempotencyKey) {
        return sync(env, appName, previousRevision, idempotencyKey);
    }

    public ReleaseRecord current(EnvType env, String appName) {
        return releases.get(appName + "|" + env);
    }

    private AdapterResult syncHttp(EnvType env, String appName, String revision, String idempotencyKey) {
        AdapterCredential cred = credentialStore.get("argocd", env);
        if (!cred.configured()) {
            return AdapterResult.fail("Argo CD 凭证未配置: " + env, false);
        }
        try {
            RestClient client = restClientBuilder.baseUrl(cred.getBaseUrl()).build();
            // Simplified: PATCH application spec source targetRevision + sync
            String body = "{\"revision\":\"" + revision + "\"}";
            client.post()
                    .uri("/api/v1/applications/{app}/sync", appName)
                    .header("Authorization", "Bearer " + cred.getToken())
                    .header("Content-Type", "application/json")
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            if (idempotencyKey != null) idempotencyDone.add(idempotencyKey);
            return AdapterResult.ok("argo-" + appName, "{\"app\":\"" + appName + "\",\"revision\":\"" + revision + "\"}");
        } catch (Exception e) {
            return AdapterResult.fail("Argo sync failed: " + e.getMessage(), true);
        }
    }

    public record ReleaseRecord(String appName, EnvType env, String revision, String syncId, String health, long at) {}
}
