package com.ops.vault;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;

@Component
@Order(1)
@RequiredArgsConstructor
public class HttpVaultClient implements VaultClient {
    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;

    @Value("${ops.vault.enabled:false}")
    private boolean enabled;
    @Value("${ops.vault.address:}")
    private String address;
    @Value("${ops.vault.token:}")
    private String token;
    @Value("${ops.vault.kv-mount:secret}")
    private String kvMount;

    @Override
    public String name() {
        return "http-vault";
    }

    @Override
    public boolean available() {
        return enabled && address != null && !address.isBlank() && token != null && !token.isBlank();
    }

    @Override
    public Optional<Map<String, String>> readSecret(String path) {
        if (!available()) return Optional.empty();
        try {
            // path like secret/ops/nacos/PROD -> /v1/secret/data/ops/nacos/PROD
            String logical = path.startsWith(kvMount + "/") ? path.substring(kvMount.length() + 1) : path;
            String uri = address + "/v1/" + kvMount + "/data/" + logical;
            String resp = restClientBuilder.build().get()
                    .uri(uri)
                    .header("X-Vault-Token", token)
                    .retrieve()
                    .body(String.class);
            JsonNode data = objectMapper.readTree(resp == null ? "{}" : resp).path("data").path("data");
            Map<String, String> map = new HashMap<>();
            Iterator<String> it = data.fieldNames();
            while (it.hasNext()) {
                String k = it.next();
                map.put(k, data.get(k).asText());
            }
            return Optional.of(map);
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
