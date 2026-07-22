package com.ops.vault;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

/**
 * File-backed secret store for local/demo (simulates Vault KV mount).
 * JSON shape: { "secret/ops/nacos/PROD": { "base-url":"...","username":"..."} }
 */
@Component
@Order(2)
@RequiredArgsConstructor
public class FileVaultClient implements VaultClient {
    private final ObjectMapper objectMapper;

    @Value("${ops.vault.file-path:./vault-secrets.json}")
    private String filePath;

    @Override
    public String name() {
        return "file-vault";
    }

    @Override
    public boolean available() {
        return Files.exists(Path.of(filePath));
    }

    @Override
    public Optional<Map<String, String>> readSecret(String path) {
        if (!available()) return Optional.empty();
        try {
            Map<String, Map<String, String>> all = objectMapper.readValue(
                    Path.of(filePath).toFile(), new TypeReference<>() {});
            return Optional.ofNullable(all.get(path));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
