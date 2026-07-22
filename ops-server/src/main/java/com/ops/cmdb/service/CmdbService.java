package com.ops.cmdb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.nacos.NacosAdapter;
import com.ops.audit.service.AuditService;
import com.ops.cmdb.model.*;
import com.ops.cmdb.repo.OpsServiceRepository;
import com.ops.cmdb.repo.ServiceBindingRepository;
import com.ops.common.BizException;
import com.ops.common.EnvType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CmdbService {
    private final OpsServiceRepository serviceRepo;
    private final ServiceBindingRepository bindingRepo;
    private final AuditService auditService;
    private final NacosAdapter nacosAdapter;
    private final ObjectMapper objectMapper;

    public List<OpsService> list() {
        return serviceRepo.findAll();
    }

    public OpsService get(String id) {
        return serviceRepo.findById(id).orElseThrow(() -> new BizException(404, "服务不存在"));
    }

    public OpsService getByKey(String serviceKey) {
        return serviceRepo.findByServiceKey(serviceKey)
                .orElseThrow(() -> new BizException(404, "服务不存在: " + serviceKey));
    }

    @Transactional
    public OpsService create(Map<String, Object> body) {
        String key = Objects.toString(body.get("serviceKey"), "").trim();
        if (key.isEmpty()) throw new BizException("serviceKey 必填");
        if (serviceRepo.existsByServiceKey(key)) throw new BizException("serviceKey 已存在");
        OpsService s = OpsService.builder()
                .serviceKey(key)
                .displayName(Objects.toString(body.getOrDefault("displayName", key), key))
                .owners(Objects.toString(body.getOrDefault("owners", ""), ""))
                .oncallGroup(Objects.toString(body.getOrDefault("oncallGroup", ""), ""))
                .repo(Objects.toString(body.getOrDefault("repo", ""), ""))
                .artifact(Objects.toString(body.getOrDefault("artifact", ""), ""))
                .healthPath(Objects.toString(body.getOrDefault("healthPath", "/actuator/health"), "/actuator/health"))
                .labelsJson(Objects.toString(body.getOrDefault("labelsJson", "{}"), "{}"))
                .expectedReplicas(body.get("expectedReplicas") == null ? 1 : Integer.parseInt(body.get("expectedReplicas").toString()))
                .status(ServiceStatus.ACTIVE)
                .build();
        OpsService saved = serviceRepo.save(s);
        auditService.record("SERVICE_CREATE", "SERVICE", saved.getId(), null, null, toJson(saved), "SUCCESS");
        return saved;
    }

    @Transactional
    public OpsService update(String id, Map<String, Object> body) {
        OpsService s = get(id);
        String before = toJson(s);
        if (body.containsKey("displayName")) s.setDisplayName(body.get("displayName").toString());
        if (body.containsKey("owners")) s.setOwners(body.get("owners").toString());
        if (body.containsKey("oncallGroup")) s.setOncallGroup(body.get("oncallGroup").toString());
        if (body.containsKey("repo")) s.setRepo(body.get("repo").toString());
        if (body.containsKey("artifact")) s.setArtifact(body.get("artifact").toString());
        if (body.containsKey("healthPath")) s.setHealthPath(body.get("healthPath").toString());
        if (body.containsKey("labelsJson")) s.setLabelsJson(body.get("labelsJson").toString());
        if (body.containsKey("expectedReplicas")) s.setExpectedReplicas(Integer.parseInt(body.get("expectedReplicas").toString()));
        if (body.containsKey("status")) s.setStatus(ServiceStatus.valueOf(body.get("status").toString()));
        OpsService saved = serviceRepo.save(s);
        auditService.record("SERVICE_UPDATE", "SERVICE", saved.getId(), null, before, toJson(saved), "SUCCESS");
        return saved;
    }

    @Transactional
    public ServiceBinding upsertBinding(String serviceId, EnvType env, BindingType type, String refJson) {
        OpsService service = get(serviceId);
        ServiceBinding binding = bindingRepo.findByServiceIdAndEnvAndBindingType(serviceId, env, type)
                .orElse(ServiceBinding.builder().service(service).env(env).bindingType(type).build());
        binding.setRefJson(refJson);
        ServiceBinding saved = bindingRepo.save(binding);
        auditService.record("BINDING_UPSERT", "BINDING", saved.getId(), null, null, refJson, "SUCCESS");
        return saved;
    }

    public List<ServiceBinding> listBindings(String serviceId) {
        get(serviceId);
        return bindingRepo.findByServiceId(serviceId);
    }

    public void requireBinding(String serviceId, EnvType env, BindingType type) {
        if (!bindingRepo.existsByServiceIdAndEnvAndBindingType(serviceId, env, type)) {
            throw new BizException("缺少 Binding: " + type + " @ " + env + "，禁止生产写操作");
        }
    }

    public List<Map<String, Object>> discoverCandidates(EnvType env) {
        return nacosAdapter.listServices(env);
    }

    @Transactional
    public OpsService importCandidate(String serviceName, EnvType env) {
        if (serviceRepo.existsByServiceKey(serviceName)) {
            return getByKey(serviceName);
        }
        OpsService created = create(Map.of(
                "serviceKey", serviceName,
                "displayName", serviceName,
                "owners", "platform"
        ));
        upsertBinding(created.getId(), env, BindingType.NACOS_NAMING,
                "{\"namespace\":\"amp\",\"serviceName\":\"" + serviceName + "\"}");
        upsertBinding(created.getId(), env, BindingType.NACOS_CONFIG,
                "{\"namespace\":\"amp\",\"group\":\"DEFAULT_GROUP\",\"dataIds\":[\"" + serviceName + ".yaml\"]}");
        return get(created.getId());
    }

    private String toJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }
}
