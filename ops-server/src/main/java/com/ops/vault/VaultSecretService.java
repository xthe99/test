package com.ops.vault;

import com.ops.adapter.AdapterCredential;
import com.ops.common.EnvType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class VaultSecretService {
    private final List<VaultClient> clients;

    public Optional<Map<String, String>> read(String path) {
        for (VaultClient c : clients) {
            if (!c.available()) continue;
            Optional<Map<String, String>> v = c.readSecret(path);
            if (v.isPresent()) return v;
        }
        return Optional.empty();
    }

    public AdapterCredential loadAdapterCredential(String adapter, EnvType env, AdapterCredential fallback) {
        String path = "secret/ops/" + adapter + "/" + env.name();
        return read(path).map(m -> AdapterCredential.builder()
                .env(env)
                .baseUrl(m.getOrDefault("base-url", m.getOrDefault("baseUrl", fallback.getBaseUrl())))
                .username(m.getOrDefault("username", fallback.getUsername()))
                .password(m.getOrDefault("password", fallback.getPassword()))
                .token(m.getOrDefault("token", fallback.getToken()))
                .namespace(m.getOrDefault("namespace", fallback.getNamespace()))
                .build()).orElse(fallback);
    }

    public Map<String, Object> health() {
        return Map.of(
                "clients", clients.stream().map(c -> Map.of(
                        "name", c.name(),
                        "available", c.available()
                )).toList()
        );
    }
}
