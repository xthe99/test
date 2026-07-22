package com.ops.adapter;

import com.ops.common.EnvType;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class AdapterCredential {
    private EnvType env;
    private String baseUrl;
    private String username;
    private String password;
    private String token;
    private String namespace;

    public boolean configured() {
        return baseUrl != null && !baseUrl.isBlank();
    }
}
