package com.ops.auth.web;

import com.ops.auth.security.OpsUserDetails;
import com.ops.auth.service.AuthService;
import com.ops.common.ApiResponse;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<Map<String, Object>> login(@RequestBody LoginReq req) {
        return ApiResponse.ok(authService.login(req.getUsername(), req.getPassword()));
    }

    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me() {
        OpsUserDetails u = authService.currentUser();
        return ApiResponse.ok(Map.of(
                "username", u.getUsername(),
                "displayName", u.getUser().getDisplayName(),
                "roles", u.getRoles().stream().map(Enum::name).toList(),
                "stepUpAt", u.getUser().getStepUpAt() == null ? "" : u.getUser().getStepUpAt().toString()
        ));
    }

    @PostMapping("/step-up")
    public ApiResponse<Void> stepUp(@RequestBody StepUpReq req) {
        authService.stepUp(req.getPassword());
        return ApiResponse.ok("二次认证成功", null);
    }

    @Data
    public static class LoginReq {
        @NotBlank
        private String username;
        @NotBlank
        private String password;
    }

    @Data
    public static class StepUpReq {
        @NotBlank
        private String password;
    }
}
