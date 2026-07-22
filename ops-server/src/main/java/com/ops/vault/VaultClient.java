package com.ops.vault;

import java.util.Map;
import java.util.Optional;

public interface VaultClient {
    String name();
    boolean available();
    Optional<Map<String, String>> readSecret(String path);
}
