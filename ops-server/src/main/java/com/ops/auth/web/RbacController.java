package com.ops.auth.web;

import com.ops.auth.model.ResourceGrant;
import com.ops.auth.service.AuthService;
import com.ops.auth.service.RbacService;
import com.ops.common.ApiResponse;
import com.ops.common.BizException;
import com.ops.common.EnvType;
import com.ops.common.OpsRole;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rbac")
@RequiredArgsConstructor
public class RbacController {
    private final RbacService rbacService;
    private final AuthService authService;

    @GetMapping("/grants")
    public ApiResponse<List<ResourceGrant>> list() {
        if (authService.hasAnyRole(OpsRole.ADMIN, OpsRole.SRE)) {
            return ApiResponse.ok(rbacService.listAll());
        }
        return ApiResponse.ok(rbacService.listByUser(authService.currentUser().getUserId()));
    }

    @PostMapping("/grants")
    public ApiResponse<ResourceGrant> grant(@RequestBody GrantReq req) {
        if (!authService.hasAnyRole(OpsRole.ADMIN)) {
            throw new BizException(403, "仅管理员可授权");
        }
        return ApiResponse.ok(rbacService.grant(req.getUserId(), req.getServiceId(), req.getEnv(), req.getPermission()));
    }

    @Data
    public static class GrantReq {
        private String userId;
        private String serviceId;
        private EnvType env;
        private String permission;
    }
}
