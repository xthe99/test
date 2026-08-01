package com.ops.policy.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.common.EnvType;
import com.ops.policy.service.PolicyService;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.model.ChangeType;
import com.ops.ticket.model.RiskLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RiskScoreService {
    private final ObjectMapper objectMapper;
    private final PolicyService policyService;

    public Map<String, Object> score(ChangeTicket ticket) {
        int score = 10;
        List<String> factors = new ArrayList<>();

        if (ticket.getEnv() == EnvType.PROD) {
            score += 30;
            factors.add("生产环境 +30");
        } else if (ticket.getEnv() == EnvType.STAGING) {
            score += 15;
            factors.add("预发环境 +15");
        }

        score += switch (ticket.getChangeType()) {
            case SQL -> 25;
            case RELEASE -> 20;
            case CONFIG -> 15;
            case DISCOVERY_OP -> 18;
            case ALERT_RULE -> 10;
            case ALERT_SILENCE -> 5;
        };
        factors.add(ticket.getChangeType() + " 基准分");

        try {
            JsonNode payload = objectMapper.readTree(ticket.getPayloadJson() == null ? "{}" : ticket.getPayloadJson());
            if (ticket.getChangeType() == ChangeType.SQL) {
                String risk = payload.path("analysis").path("risk").asText("LOW");
                if ("HIGH".equalsIgnoreCase(risk)) {
                    score += 25;
                    factors.add("SQL 高危检测 +25");
                }
            }
            if (payload.path("canary").asBoolean(false) || "CANARY".equalsIgnoreCase(payload.path("strategy").asText())) {
                score -= 8;
                factors.add("金丝雀策略 -8");
            }
            if (payload.path("grayPercent").asInt(100) < 100 || payload.path("grayIps").isArray()) {
                score -= 5;
                factors.add("配置灰度 -5");
            }
        } catch (Exception ignored) {
        }

        try {
            policyService.assertNotFrozen(ticket.getEnv(), true);
        } catch (Exception e) {
            // ignore
        }
        // freeze active without exempt adds risk
        try {
            policyService.assertNotFrozen(ticket.getEnv(), false);
        } catch (Exception e) {
            score += 20;
            factors.add("冻结期内变更 +20");
        }

        score = Math.max(0, Math.min(100, score));
        RiskLevel level = score >= 75 ? RiskLevel.L4 : score >= 55 ? RiskLevel.L3 : score >= 35 ? RiskLevel.L2 : RiskLevel.L1;

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("score", score);
        result.put("level", level.name());
        result.put("factors", factors);
        result.put("ticketNo", ticket.getTicketNo());
        return result;
    }
}
