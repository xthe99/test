package com.ops.cmdb.web;

import com.ops.cmdb.model.BindingType;
import com.ops.cmdb.model.OpsService;
import com.ops.cmdb.model.ServiceBinding;
import com.ops.cmdb.service.CmdbService;
import com.ops.common.ApiResponse;
import com.ops.common.EnvType;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/services")
@RequiredArgsConstructor
public class CmdbController {
    private final CmdbService cmdbService;

    @GetMapping
    public ApiResponse<List<OpsService>> list() {
        return ApiResponse.ok(cmdbService.list());
    }

    @GetMapping("/{id}")
    public ApiResponse<OpsService> get(@PathVariable String id) {
        return ApiResponse.ok(cmdbService.get(id));
    }

    @PostMapping
    public ApiResponse<OpsService> create(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(cmdbService.create(body));
    }

    @PutMapping("/{id}")
    public ApiResponse<OpsService> update(@PathVariable String id, @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(cmdbService.update(id, body));
    }

    @GetMapping("/{id}/bindings")
    public ApiResponse<List<ServiceBinding>> bindings(@PathVariable String id) {
        return ApiResponse.ok(cmdbService.listBindings(id));
    }

    @PostMapping("/{id}/bindings")
    public ApiResponse<ServiceBinding> upsertBinding(@PathVariable String id, @RequestBody BindingReq req) {
        return ApiResponse.ok(cmdbService.upsertBinding(id, req.getEnv(), req.getBindingType(), req.getRefJson()));
    }

    @GetMapping("/discover/candidates")
    public ApiResponse<List<Map<String, Object>>> discover(@RequestParam(defaultValue = "DEV") EnvType env) {
        return ApiResponse.ok(cmdbService.discoverCandidates(env));
    }

    @PostMapping("/discover/import")
    public ApiResponse<OpsService> importCandidate(@RequestBody ImportReq req) {
        return ApiResponse.ok(cmdbService.importCandidate(req.getServiceName(), req.getEnv()));
    }

    @Data
    public static class BindingReq {
        private EnvType env;
        private BindingType bindingType;
        private String refJson;
    }

    @Data
    public static class ImportReq {
        private String serviceName;
        private EnvType env = EnvType.DEV;
    }
}
