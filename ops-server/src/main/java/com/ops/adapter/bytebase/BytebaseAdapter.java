package com.ops.adapter.bytebase;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.AdapterHealth;
import com.ops.adapter.AdapterResult;
import com.ops.adapter.OpsAdapter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class BytebaseAdapter implements OpsAdapter {
    private final ObjectMapper objectMapper;
    private final Set<String> idempotencyDone = ConcurrentHashMap.newKeySet();

    @Override
    public String name() {
        return "bytebase";
    }

    @Override
    public AdapterHealth health() {
        return new AdapterHealth(name(), true, "mock-ready");
    }

    public Map<String, Object> analyze(String sql) {
        boolean dangerous = sql.toLowerCase().contains("drop ")
                || sql.toLowerCase().contains("truncate ")
                || sql.toLowerCase().contains("delete from");
        return Map.of(
                "risk", dangerous ? "HIGH" : "LOW",
                "warnings", dangerous ? java.util.List.of("检测到高危语句") : java.util.List.of(),
                "estimatedRows", dangerous ? 10000 : 10
        );
    }

    public AdapterResult execute(String sql, String idempotencyKey) {
        if (idempotencyKey != null && idempotencyDone.contains(idempotencyKey)) {
            return AdapterResult.ok("dup", "{\"idempotent\":true}");
        }
        if (sql.toLowerCase().contains("syntax error")) {
            return AdapterResult.fail("SQL 语法错误", false);
        }
        String taskId = "bb-" + UUID.randomUUID();
        if (idempotencyKey != null) idempotencyDone.add(idempotencyKey);
        try {
            return AdapterResult.ok(taskId, objectMapper.writeValueAsString(Map.of(
                    "taskId", taskId,
                    "affectedRows", 1,
                    "status", "DONE"
            )));
        } catch (Exception e) {
            return AdapterResult.fail(e.getMessage(), true);
        }
    }
}
