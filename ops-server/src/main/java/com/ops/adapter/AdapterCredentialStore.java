package com.ops.adapter;

import com.ops.common.BizException;
import com.ops.common.EnvType;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Simulates Vault/KMS-backed per-env credentials.
 * Secrets come from configuration (env vars / secret mount), never hardcoded in code.
 */
@Component
@ConfigurationProperties(prefix = "ops.credentials")
public class AdapterCredentialStore {
    /** adapter -> env -> props */
    private Map<String, Map<String, Map<String, String>>> adapters = new HashMap<>();

    public Map<String, Map<String, Map<String, String>>> getAdapters() {
        return adapters;
    }

    public void setAdapters(Map<String, Map<String, Map<String, String>>> adapters) {
        this.adapters = adapters;
    }

    public AdapterCredential get(String adapter, EnvType env) {
        Map<String, Map<String, String>> byEnv = adapters.getOrDefault(adapter, Map.of());
        Map<String, String> props = byEnv.getOrDefault(env.name(), Map.of());
        return AdapterCredential.builder()
                .env(env)
                .baseUrl(props.getOrDefault("base-url", props.getOrDefault("baseUrl", "")))
                .username(props.getOrDefault("username", ""))
                .password(props.getOrDefault("password", ""))
                .token(props.getOrDefault("token", ""))
                .namespace(props.getOrDefault("namespace", ""))
                .build();
    }

    public AdapterCredential requireConfigured(String adapter, EnvType env) {
        AdapterCredential cred = get(adapter, env);
        if (!cred.configured()) {
            throw new BizException("未配置 " + adapter + " @ " + env + " 凭证/地址（ops.credentials.adapters）");
        }
        return cred;
    }

    public Map<EnvType, Boolean> configuredEnvs(String adapter) {
        Map<EnvType, Boolean> map = new EnumMap<>(EnvType.class);
        for (EnvType env : EnvType.values()) {
            map.put(env, get(adapter, env).configured());
        }
        return map;
    }
}
