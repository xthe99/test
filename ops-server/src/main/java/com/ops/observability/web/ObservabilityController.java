package com.ops.observability.web;

import com.ops.auth.service.RbacService;
import com.ops.common.ApiResponse;
import com.ops.common.EnvType;
import com.ops.observability.service.ObservabilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/observability")
@RequiredArgsConstructor
public class ObservabilityController {
    private final ObservabilityService observabilityService;
    private final RbacService rbacService;

    @GetMapping("/{serviceId}/links")
    public ApiResponse<Map<String, Object>> links(@PathVariable String serviceId,
                                                  @RequestParam(defaultValue = "DEV") EnvType env) throws Exception {
        rbacService.assertCanRead(serviceId, env);
        return ApiResponse.ok(observabilityService.deepLinks(serviceId, env));
    }
}
