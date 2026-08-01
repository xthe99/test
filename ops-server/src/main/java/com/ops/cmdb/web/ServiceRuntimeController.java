package com.ops.cmdb.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.nacos.NacosAdapter;
import com.ops.adapter.prometheus.PrometheusAdapter;
import com.ops.cmdb.model.BindingType;
import com.ops.cmdb.model.ServiceBinding;
import com.ops.cmdb.service.CmdbService;
import com.ops.common.ApiResponse;
import com.ops.common.BizException;
import com.ops.common.EnvType;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 服务运行时只读视图（配置 / 实例 / Diff）。
 * HTTP 路径沿用 /api/nacos 以保持前端兼容；实现归属 CMDB/服务工作台，不再放在 adapter 包。
 */
@RestController
@RequestMapping("/api/nacos")
@RequiredArgsConstructor
public class ServiceRuntimeController {
    private final NacosAdapter nacosAdapter;
    private final CmdbService cmdbService;
    private final ObjectMapper objectMapper;
    private final PrometheusAdapter prometheusAdapter;

    @GetMapping("/configs")
    public ApiResponse<Map<String, Object>> getConfig(
            @RequestParam String serviceId,
            @RequestParam EnvType env,
            @RequestParam(required = false) String dataId) throws Exception {
        ServiceBinding binding = cmdbService.listBindings(serviceId).stream()
                .filter(b -> b.getEnv() == env && b.getBindingType() == BindingType.NACOS_CONFIG)
                .findFirst()
                .orElseThrow(() -> new BizException("缺少 NACOS_CONFIG Binding"));
        JsonNode ref = objectMapper.readTree(binding.getRefJson());
        String namespace = ref.path("namespace").asText("amp");
        String group = ref.path("group").asText("DEFAULT_GROUP");
        String resolvedDataId = dataId;
        if (resolvedDataId == null || resolvedDataId.isBlank()) {
            if (ref.path("dataIds").isArray() && !ref.path("dataIds").isEmpty()) {
                resolvedDataId = ref.path("dataIds").get(0).asText();
            } else {
                resolvedDataId = cmdbService.get(serviceId).getServiceKey() + ".yaml";
            }
        }
        var entry = nacosAdapter.getConfig(env, namespace, group, resolvedDataId);
        Map<String, Object> result = new HashMap<>();
        result.put("namespace", namespace);
        result.put("group", group);
        result.put("dataId", resolvedDataId);
        result.put("exists", entry != null);
        if (entry != null) {
            result.put("content", entry.content());
            result.put("version", entry.version());
            result.put("updatedAt", entry.updatedAt().toString());
        }
        return ApiResponse.ok(result);
    }

    @GetMapping("/configs/diff")
    public ApiResponse<Map<String, Object>> diff(
            @RequestParam String serviceId,
            @RequestParam EnvType leftEnv,
            @RequestParam EnvType rightEnv) throws Exception {
        var left = getConfig(serviceId, leftEnv, null).getData();
        var right = getConfig(serviceId, rightEnv, null).getData();
        return ApiResponse.ok(Map.of("left", left, "right", right));
    }

    @GetMapping("/instances")
    public ApiResponse<Map<String, Object>> instances(
            @RequestParam String serviceId,
            @RequestParam EnvType env) throws Exception {
        var service = cmdbService.get(serviceId);
        ServiceBinding binding = cmdbService.listBindings(serviceId).stream()
                .filter(b -> b.getEnv() == env && b.getBindingType() == BindingType.NACOS_NAMING)
                .findFirst()
                .orElse(null);
        String serviceName = service.getServiceKey();
        if (binding != null) {
            JsonNode ref = objectMapper.readTree(binding.getRefJson());
            serviceName = ref.path("serviceName").asText(serviceName);
        }
        List<NacosAdapter.InstanceView> list = nacosAdapter.listInstances(env, serviceName);
        long healthy = list.stream().filter(NacosAdapter.InstanceView::healthy).count();
        Integer expected = service.getExpectedReplicas();
        return ApiResponse.ok(Map.of(
                "serviceName", serviceName,
                "instances", list,
                "healthyCount", healthy,
                "expectedReplicas", expected == null ? 0 : expected,
                "mismatch", expected != null && healthy != expected.longValue(),
                "sli", prometheusAdapter.serviceSli(service.getServiceKey())
        ));
    }
}
