package com.ops.auth.web;

import com.ops.auth.sso.SsoProperties;
import com.ops.auth.sso.SsoService;
import com.ops.common.ApiResponse;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth/sso")
@RequiredArgsConstructor
public class SsoController {
    private final SsoService ssoService;
    private final SsoProperties props;

    @GetMapping("/status")
    public ApiResponse<Map<String, Object>> status() {
        return ApiResponse.ok(ssoService.status());
    }

    @GetMapping("/login")
    public void login(HttpServletResponse response) throws IOException {
        String state = UUID.randomUUID().toString();
        response.sendRedirect(ssoService.buildAuthorizeUrl(state));
    }

    /** Local demo IdP: issues demo-{user} code and redirects to callback */
    @GetMapping("/demo-authorize")
    public void demoAuthorize(@RequestParam String state,
                              @RequestParam(defaultValue = "sre") String user,
                              HttpServletResponse response) throws IOException {
        String url = UriComponentsBuilder.fromUriString(props.getRedirectUri())
                .queryParam("code", "demo-" + user)
                .queryParam("state", state)
                .build().toUriString();
        response.sendRedirect(url);
    }

    @GetMapping("/callback")
    public void callback(@RequestParam String code,
                         @RequestParam(required = false) String state,
                         HttpServletResponse response) throws IOException {
        Map<String, Object> result = ssoService.handleCallback(code, state);
        String redirect = UriComponentsBuilder.fromUriString(props.getFrontendRedirect())
                .queryParam("ssoToken", result.get("token"))
                .queryParam("username", result.get("username"))
                .build().toUriString();
        response.sendRedirect(redirect);
    }
}
