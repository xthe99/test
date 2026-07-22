package com.ops.auth.sso;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "ops.sso")
public class SsoProperties {
    /** local | oidc */
    private String mode = "local";
    private String clientId = "";
    private String clientSecret = "";
    private String issuer = "";
    private String authorizationUri = "";
    private String tokenUri = "";
    private String userInfoUri = "";
    private String redirectUri = "http://localhost:8088/api/auth/sso/callback";
    private String frontendRedirect = "http://localhost:5173/login";
    private String scopes = "openid profile email";
}
