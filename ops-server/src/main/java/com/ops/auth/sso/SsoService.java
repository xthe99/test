package com.ops.auth.sso;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.auth.model.UserAccount;
import com.ops.auth.repo.UserAccountRepository;
import com.ops.auth.security.JwtService;
import com.ops.common.BizException;
import com.ops.common.OpsRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SsoService {
    private final SsoProperties props;
    private final UserAccountRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;

    public Map<String, Object> status() {
        return Map.of(
                "mode", props.getMode(),
                "enabled", isOidc(),
                "authorizationUri", props.getAuthorizationUri() == null ? "" : props.getAuthorizationUri()
        );
    }

    public boolean isOidc() {
        return "oidc".equalsIgnoreCase(props.getMode());
    }

    public String buildAuthorizeUrl(String state) {
        // Real IdP when authorizationUri configured; otherwise local demo IdP.
        if (props.getAuthorizationUri() == null || props.getAuthorizationUri().isBlank()) {
            return UriComponentsBuilder.fromPath("/api/auth/sso/demo-authorize")
                    .queryParam("state", state)
                    .queryParam("user", "sre")
                    .queryParam("redirect_uri", props.getRedirectUri())
                    .build().toUriString();
        }
        return UriComponentsBuilder.fromUriString(props.getAuthorizationUri())
                .queryParam("response_type", "code")
                .queryParam("client_id", props.getClientId())
                .queryParam("redirect_uri", props.getRedirectUri())
                .queryParam("scope", props.getScopes())
                .queryParam("state", state)
                .build(true).toUriString();
    }

    @Transactional
    public Map<String, Object> handleCallback(String code, String state) {
        String username;
        String displayName;
        if (code != null && code.startsWith("demo-")) {
            username = code.substring("demo-".length());
            displayName = "SSO-" + username;
        } else if (isOidc() && props.getTokenUri() != null && !props.getTokenUri().isBlank()) {
            JsonNode token = exchangeCode(code);
            JsonNode userInfo = fetchUserInfo(token.path("access_token").asText());
            username = text(userInfo, "preferred_username", text(userInfo, "email", "sso-user"));
            displayName = text(userInfo, "name", username);
        } else {
            throw new BizException("SSO 回调无效：缺少可用 code / token 端点");
        }
        UserAccount user = userRepo.findByUsername(username).orElseGet(() -> {
            UserAccount u = UserAccount.builder()
                    .username(username)
                    .displayName(displayName)
                    .passwordHash(passwordEncoder.encode(UUID.randomUUID().toString()))
                    .roles(new HashSet<>(Set.of(OpsRole.DEVELOPER)))
                    .enabled(true)
                    .build();
            return userRepo.save(u);
        });
        List<String> roles = user.getRoles().stream().map(Enum::name).toList();
        String jwt = jwtService.issue(user.getUsername(), user.getId(), roles);
        return Map.of(
                "token", jwt,
                "username", user.getUsername(),
                "displayName", user.getDisplayName(),
                "roles", roles,
                "state", state == null ? "" : state
        );
    }

    private JsonNode exchangeCode(String code) {
        try {
            String body = "grant_type=authorization_code"
                    + "&code=" + enc(code)
                    + "&redirect_uri=" + enc(props.getRedirectUri())
                    + "&client_id=" + enc(props.getClientId())
                    + "&client_secret=" + enc(props.getClientSecret());
            String resp = restClientBuilder.build().post()
                    .uri(props.getTokenUri())
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .body(body)
                    .retrieve()
                    .body(String.class);
            return objectMapper.readTree(resp == null ? "{}" : resp);
        } catch (Exception e) {
            throw new BizException("OIDC token 交换失败: " + e.getMessage());
        }
    }

    private JsonNode fetchUserInfo(String accessToken) {
        try {
            String resp = restClientBuilder.build().get()
                    .uri(props.getUserInfoUri())
                    .header("Authorization", "Bearer " + accessToken)
                    .retrieve()
                    .body(String.class);
            return objectMapper.readTree(resp == null ? "{}" : resp);
        } catch (Exception e) {
            throw new BizException("OIDC userInfo 失败: " + e.getMessage());
        }
    }

    private String text(JsonNode n, String field, String def) {
        JsonNode v = n.get(field);
        return v == null || v.isNull() || v.asText().isBlank() ? def : v.asText();
    }

    private String enc(String v) {
        return URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8);
    }
}
