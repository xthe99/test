package com.ops.ticket.executor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.AdapterResult;
import com.ops.adapter.nacos.NacosAdapter;
import com.ops.cmdb.model.BindingType;
import com.ops.cmdb.service.CmdbService;
import com.ops.common.BizException;
import com.ops.common.EnvType;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;
import com.ops.ticket.model.ConfigSnapshot;
import com.ops.ticket.repo.ConfigSnapshotRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ConfigChangeExecutor implements ChangeExecutor {
    private final NacosAdapter nacosAdapter;
    private final CmdbService cmdbService;
    private final ConfigSnapshotRepository snapshotRepo;
    private final ObjectMapper objectMapper;

    @Override
    public ChangeType supportType() {
        return ChangeType.CONFIG;
    }

    @Override
    public AdapterResult execute(ChangeTicket ticket) {
        cmdbService.requireBinding(ticket.getServiceId(), ticket.getEnv(), BindingType.NACOS_CONFIG);
        try {
            JsonNode payload = objectMapper.readTree(ticket.getPayloadJson());
            String namespace = text(payload, "namespace", "amp");
            String group = text(payload, "group", "DEFAULT_GROUP");
            String dataId = text(payload, "dataId", ticket.getServiceKey() + ".yaml");
            String content = text(payload, "content", "");
            boolean rollback = payload.path("rollback").asBoolean(false);
            if (rollback) {
                long version = payload.path("targetVersion").asLong(0);
                // find snapshot
                var snaps = snapshotRepo.findByServiceIdAndEnvOrderByCreatedAtDesc(ticket.getServiceId(), ticket.getEnv());
                ConfigSnapshot target = snaps.stream().filter(s -> version == 0 || (s.getVersion() != null && s.getVersion() == version))
                        .findFirst().orElseThrow(() -> new BizException("找不到回滚快照"));
                content = target.getContent();
                dataId = target.getDataId();
                group = target.getGroupName();
                namespace = target.getNamespace();
            }

            // snapshot current before publish
            var current = nacosAdapter.getConfig(ticket.getEnv(), namespace, group, dataId);
            if (current != null) {
                snapshotRepo.save(ConfigSnapshot.builder()
                        .serviceId(ticket.getServiceId())
                        .ticketId(ticket.getId())
                        .env(ticket.getEnv())
                        .dataId(dataId)
                        .groupName(group)
                        .namespace(namespace)
                        .version(current.version())
                        .content(current.content())
                        .build());
            }

            AdapterResult result = nacosAdapter.publish(
                    ticket.getEnv(), namespace, group, dataId, content, ticket.getIdempotencyKey(),
                    payload.path("grayPercent").asInt(100),
                    grayIps(payload.path("grayIps")));
            if (result.isSuccess()) {
                var after = nacosAdapter.getConfig(ticket.getEnv(), namespace, group, dataId);
                if (after != null) {
                    snapshotRepo.save(ConfigSnapshot.builder()
                            .serviceId(ticket.getServiceId())
                            .ticketId(ticket.getId())
                            .env(ticket.getEnv())
                            .dataId(dataId)
                            .groupName(group)
                            .namespace(namespace)
                            .version(after.version())
                            .content(after.content())
                            .build());
                }
            }
            return result;
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            return AdapterResult.fail(e.getMessage(), true);
        }
    }

    private String text(JsonNode node, String field, String def) {
        JsonNode v = node.get(field);
        return v == null || v.isNull() ? def : v.asText();
    }

    private java.util.List<String> grayIps(JsonNode node) {
        java.util.List<String> ips = new java.util.ArrayList<>();
        if (node != null && node.isArray()) {
            node.forEach(n -> ips.add(n.asText()));
        }
        return ips;
    }
}
