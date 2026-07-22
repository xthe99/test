package com.ops.adapter.bytebase;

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
public class BytebaseAdapter implements OpsAdapter {
    private final ObjectMapper objectMapper;
    private final AdapterCredentialStore credentialStore;
    private final RestClient.Builder restClientBuilder;
    private final Set<String> idempotencyDone = ConcurrentHashMap.newKeySet();

    @Value("${ops.adapters.bytebase.mode:mock}")
    private String mode;

    @Override
    public String name() {
        return "bytebase";
    }

    @Override
    public AdapterHealth health() {
        if ("http".equalsIgnoreCase(mode)) {
            boolean any = credentialStore.configuredEnvs("bytebase").values().stream().anyMatch(Boolean::booleanValue);
            return new AdapterHealth(name(), any, any ? "http-mode" : "http-mode-no-cred");
        }
        return new AdapterHealth(name(), true, "mock-ready");
    }

    public Map<String, Object> analyze(String sql) {
        if ("http".equalsIgnoreCase(mode)) {
            AdapterCredential cred = credentialStore.get("bytebase", EnvType.DEV);
            if (cred.configured()) {
                try {
                    String resp = restClientBuilder.baseUrl(cred.getBaseUrl()).build()
                            .post()
                            .uri("/v1/sql/advise")
                            .header("Authorization", "Bearer " + cred.getToken())
                            .header("Content-Type", "application/json")
                            .body("{\"statement\":" + objectMapper.writeValueAsString(sql) + "}")
                            .retrieve()
                            .body(String.class);
                    return Map.of("risk", "REMOTE", "raw", resp == null ? "" : resp, "estimatedRows", 0);
                } catch (Exception ignored) {
                    // fall through to local heuristics
                }
            }
        }
        boolean dangerous = sql.toLowerCase().contains("drop ")
                || sql.toLowerCase().contains("truncate ")
                || sql.toLowerCase().contains("delete from");
        return Map.of(
                "risk", dangerous ? "HIGH" : "LOW",
                "warnings", dangerous ? java.util.List.of("检测到高危语句") : java.util.List.of(),
                "estimatedRows", dangerous ? 10000 : 10
        );
    }

    public AdapterResult execute(String sql, String idempotencyKey) {
        return execute(EnvType.DEV, sql, idempotencyKey);
    }

    public AdapterResult execute(EnvType env, String sql, String idempotencyKey) {
        if (idempotencyKey != null && idempotencyDone.contains(idempotencyKey)) {
            return AdapterResult.ok("dup", "{\"idempotent\":true}");
        }
        if ("http".equalsIgnoreCase(mode)) {
            AdapterCredential cred = credentialStore.get("bytebase", env);
            if (!cred.configured()) {
                return AdapterResult.fail("Bytebase 凭证未配置: " + env, false);
            }
            try {
                String resp = restClientBuilder.baseUrl(cred.getBaseUrl()).build()
                        .post()
                        .uri("/v1/issues")
                        .header("Authorization", "Bearer " + cred.getToken())
                        .header("Content-Type", "application/json")
                        .body("{\"title\":\"ops-sql\",\"description\":" + objectMapper.writeValueAsString(sql) + "}")
                        .retrieve()
                        .body(String.class);
                if (idempotencyKey != null) idempotencyDone.add(idempotencyKey);
                return AdapterResult.ok("bb-remote", resp == null ? "{}" : resp);
            } catch (Exception e) {
                return AdapterResult.fail("Bytebase execute failed: " + e.getMessage(), true);
            }
        }
        if (sql.toLowerCase().contains("syntax error")) {
            return AdapterResult.fail("SQL 语法错误", false);
        }
        String taskId = "bb-" + UUID.randomUUID();
        if (idempotencyKey != null) idempotencyDone.add(idempotencyKey);
        try {
            return AdapterResult.ok(taskId, objectMapper.writeValueAsString(Map.of(
                    "taskId", taskId,
                    "affectedRows", 1,
                    "status", "DONE"
            )));
        } catch (Exception e) {
            return AdapterResult.fail(e.getMessage(), true);
        }
    }
}
