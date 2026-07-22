package com.ops.auth.service;

import com.ops.auth.model.UserAccount;
import com.ops.auth.repo.UserAccountRepository;
import com.ops.auth.security.JwtService;
import com.ops.auth.security.OpsUserDetails;
import com.ops.common.BizException;
import com.ops.common.OpsRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserAccountRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public Map<String, Object> login(String username, String password) {
        UserAccount user = userRepo.findByUsername(username)
                .orElseThrow(() -> new BizException(401, "用户名或密码错误"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BizException(401, "用户名或密码错误");
        }
        List<String> roles = user.getRoles().stream().map(Enum::name).toList();
        String token = jwtService.issue(user.getUsername(), user.getId(), roles);
        return Map.of(
                "token", token,
                "username", user.getUsername(),
                "displayName", user.getDisplayName() == null ? user.getUsername() : user.getDisplayName(),
                "roles", roles
        );
    }

    public OpsUserDetails currentUser() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof OpsUserDetails details)) {
            throw new BizException(401, "未登录");
        }
        return details;
    }

    @Transactional
    public void stepUp(String password) {
        OpsUserDetails details = currentUser();
        if (!passwordEncoder.matches(password, details.getUser().getPasswordHash())) {
            throw new BizException(401, "二次认证失败");
        }
        UserAccount user = userRepo.findById(details.getUserId()).orElseThrow();
        user.setStepUpAt(Instant.now());
        userRepo.save(user);
    }

    public boolean hasFreshStepUp(UserAccount user, long withinSeconds) {
        UserAccount fresh = userRepo.findById(user.getId()).orElse(user);
        return fresh.getStepUpAt() != null
                && fresh.getStepUpAt().isAfter(Instant.now().minusSeconds(withinSeconds));
    }

    public boolean hasAnyRole(OpsRole... roles) {
        var current = currentUser().getRoles();
        for (OpsRole role : roles) {
            if (current.contains(role) || current.contains(OpsRole.ADMIN)) {
                return true;
            }
        }
        return false;
    }
}
