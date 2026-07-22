package com.ops.ticket.web;

import com.ops.auth.service.RbacService;
import com.ops.common.ApiResponse;
import com.ops.common.EnvType;
import com.ops.ticket.model.ConfigSnapshot;
import com.ops.ticket.repo.ConfigSnapshotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/config-snapshots")
@RequiredArgsConstructor
public class SnapshotController {
    private final ConfigSnapshotRepository snapshotRepository;
    private final RbacService rbacService;

    @GetMapping
    public ApiResponse<List<ConfigSnapshot>> list(@RequestParam String serviceId,
                                                  @RequestParam EnvType env) {
        rbacService.assertCanRead(serviceId, env);
        return ApiResponse.ok(snapshotRepository.findByServiceIdAndEnvOrderByCreatedAtDesc(serviceId, env));
    }
}
