package com.ops.auth.service;

import com.ops.auth.model.ResourceGrant;
import com.ops.auth.repo.ResourceGrantRepository;
import com.ops.auth.security.OpsUserDetails;
import com.ops.common.BizException;
import com.ops.common.EnvType;
import com.ops.common.OpsRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RbacService {
    private final ResourceGrantRepository grantRepo;
    private final AuthService authService;

    public void assertCanRead(String serviceId, EnvType env) {
        assertPerm(serviceId, env, "READ");
    }

    public void assertCanWrite(String serviceId, EnvType env) {
        assertPerm(serviceId, env, "WRITE");
    }

    public void assertCanApprove(String serviceId, EnvType env) {
        assertPerm(serviceId, env, "APPROVE");
    }

    public void assertPerm(String serviceId, EnvType env, String permission) {
        OpsUserDetails user = authService.currentUser();
        if (user.getRoles().contains(OpsRole.ADMIN)) {
            return;
        }
        if (user.getRoles().contains(OpsRole.AUDITOR) && !"READ".equals(permission)) {
            throw new BizException(403, "审计角色仅可读");
        }

        List<ResourceGrant> grants = grantRepo.findByUserId(user.getUserId());
        if (grants.isEmpty()) {
            // bootstrap: no explicit grants => role matrix
            assertByRole(permission);
            return;
        }
        if (matches(grants, serviceId, env, permission)) {
            return;
        }
        throw new BizException(403, "无权限: " + permission + " service=" + serviceId + " env=" + env);
    }

    private void assertByRole(String permission) {
        if ("READ".equals(permission)) {
            if (authService.hasAnyRole(OpsRole.SRE, OpsRole.DEVELOPER, OpsRole.DBA, OpsRole.ONCALL, OpsRole.AUDITOR)) {
                return;
            }
        } else if ("WRITE".equals(permission)) {
            if (authService.hasAnyRole(OpsRole.SRE, OpsRole.DEVELOPER, OpsRole.DBA, OpsRole.ONCALL)) {
                return;
            }
        } else if ("APPROVE".equals(permission)) {
            if (authService.hasAnyRole(OpsRole.SRE, OpsRole.DBA, OpsRole.ONCALL)) {
                return;
            }
        }
        throw new BizException(403, "角色无权: " + permission);
    }

    private boolean matches(List<ResourceGrant> grants, String serviceId, EnvType env, String permission) {
        for (ResourceGrant g : grants) {
            boolean serviceOk = "*".equals(g.getServiceId()) || g.getServiceId().equals(serviceId);
            boolean envOk = g.getEnv() == null || g.getEnv() == env;
            if (!serviceOk || !envOk) {
                continue;
            }
            if (permission.equals(g.getPermission())) {
                return true;
            }
            // WRITE/APPROVE implies READ
            if ("READ".equals(permission) && ("WRITE".equals(g.getPermission()) || "APPROVE".equals(g.getPermission()))) {
                return true;
            }
            // APPROVE implies WRITE for approvers acting as operators in demo? No — keep strict.
        }
        return false;
    }

    public List<ResourceGrant> listByUser(String userId) {
        return grantRepo.findByUserId(userId);
    }

    public List<ResourceGrant> listAll() {
        return grantRepo.findAll();
    }

    @Transactional
    public ResourceGrant grant(String userId, String serviceId, EnvType env, String permission) {
        ResourceGrant g = ResourceGrant.builder()
                .userId(userId)
                .serviceId(serviceId == null || serviceId.isBlank() ? "*" : serviceId)
                .env(env)
                .permission(permission)
                .build();
        return grantRepo.save(g);
    }
}
