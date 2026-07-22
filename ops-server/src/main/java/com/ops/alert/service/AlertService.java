package com.ops.alert.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.alert.model.AlertEvent;
import com.ops.alert.model.AlertPostmortem;
import com.ops.alert.model.AlertSilence;
import com.ops.alert.repo.AlertEventRepository;
import com.ops.alert.repo.AlertPostmortemRepository;
import com.ops.alert.repo.AlertSilenceRepository;
import com.ops.audit.service.AuditService;
import com.ops.auth.service.AuthService;
import com.ops.cmdb.repo.OpsServiceRepository;
import com.ops.common.BizException;
import com.ops.oncall.service.OncallService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AlertService {
    private final AlertEventRepository repo;
    private final AlertSilenceRepository silenceRepo;
    private final AlertPostmortemRepository postmortemRepo;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;
    private final AuthService authService;
    private final OncallService oncallService;
    private final OpsServiceRepository serviceRepository;

    @Value("${ops.alert.rule-base-url:https://github.com/example/alert-rules}")
    private String ruleBaseUrl;

    public List<AlertEvent> listOpen() {
        return repo.findByStatusInOrderByUpdatedAtDesc(List.of("FIRING", "CLAIMED"));
    }

    public List<AlertEvent> listByService(String serviceKey) {
        return repo.findByServiceKeyOrderByUpdatedAtDesc(serviceKey);
    }

    public AlertEvent get(String id) {
        return repo.findById(id).orElseThrow(() -> new BizException(404, "告警不存在"));
    }

    public Map<String, Object> ruleDeepLink(String serviceKey) {
        return Map.of(
                "rulesUrl", ruleBaseUrl + "?service=" + (serviceKey == null ? "" : serviceKey),
                "note", "P0/P1 规则编辑器外置，Portal 仅深链"
        );
    }

    @Transactional
    public void ingestWebhook(Map<String, Object> body) {
        try {
            JsonNode root = objectMapper.valueToTree(body);
            JsonNode alerts = root.path("alerts");
            if (!alerts.isArray()) return;
            for (JsonNode a : alerts) {
                String fingerprint = a.path("fingerprint").asText(java.util.UUID.randomUUID().toString());
                String status = a.path("status").asText("firing").equalsIgnoreCase("resolved") ? "RESOLVED" : "FIRING";
                String alertName = a.path("labels").path("alertname").asText("unknown");
                String serviceKey = a.path("labels").path("service").asText(
                        a.path("labels").path("app").asText(""));
                String severity = a.path("labels").path("severity").asText("warning");

                if ("FIRING".equals(status) && isSilenced(serviceKey, alertName)) {
                    continue;
                }

                AlertEvent event = repo.findByFingerprintAndStatus(fingerprint, "FIRING")
                        .orElse(AlertEvent.builder().fingerprint(fingerprint).build());
                event.setAlertName(alertName);
                event.setServiceKey(serviceKey);
                event.setSeverity(severity);
                event.setStatus(status.equals("RESOLVED") ? "RESOLVED" : "FIRING");
                event.setLabelsJson(a.path("labels").toString());
                event.setAnnotationsJson(a.path("annotations").toString());
                event.setStartsAt(Instant.now());
                event.setUpdatedAt(Instant.now());
                if ("RESOLVED".equals(event.getStatus())) {
                    event.setEndsAt(Instant.now());
                }
                repo.save(event);
                if ("FIRING".equals(event.getStatus())) {
                    String group = serviceRepository.findByServiceKey(serviceKey)
                            .map(s -> s.getOncallGroup() == null || s.getOncallGroup().isBlank() ? "amp-oncall" : s.getOncallGroup())
                            .orElse("amp-oncall");
                    oncallService.notifyGroup(group, "告警触发: " + alertName + " [" + severity + "]", "/alerts");
                }
            }
        } catch (Exception e) {
            throw new BizException("告警接入失败: " + e.getMessage());
        }
    }

    public boolean isSilenced(String serviceKey, String alertName) {
        Instant now = Instant.now();
        return silenceRepo.findByActiveTrueAndEndsAtAfter(now).stream().anyMatch(s -> {
            boolean serviceOk = s.getServiceKey() == null || s.getServiceKey().isBlank()
                    || s.getServiceKey().equals(serviceKey) || "*".equals(s.getServiceKey());
            boolean matcherOk = s.getMatcher() == null || s.getMatcher().isBlank()
                    || s.getMatcher().contains(alertName) || "*".equals(s.getMatcher());
            return serviceOk && matcherOk && s.getEndsAt() != null && s.getEndsAt().isAfter(now);
        });
    }

    @Transactional
    public AlertSilence createSilence(String serviceKey, String matcher, String reason, long minutes) {
        if (minutes <= 0 || minutes > 24 * 60) {
            throw new BizException("静默时长需在 1 分钟 ~ 24 小时");
        }
        if (serviceKey == null || serviceKey.isBlank()) {
            throw new BizException("禁止无服务范围的全局永久静默，必须指定 serviceKey");
        }
        AlertSilence silence = AlertSilence.builder()
                .serviceKey(serviceKey)
                .matcher(matcher)
                .reason(reason)
                .createdBy(authService.currentUser().getUsername())
                .startsAt(Instant.now())
                .endsAt(Instant.now().plus(minutes, ChronoUnit.MINUTES))
                .active(true)
                .build();
        AlertSilence saved = silenceRepo.save(silence);
        auditService.record("ALERT_SILENCE", "ALERT_SILENCE", saved.getId(), null, null,
                serviceKey + "|" + matcher + "|" + minutes + "m", "SUCCESS");
        return saved;
    }

    public List<AlertSilence> listSilences() {
        return silenceRepo.findByActiveTrueAndEndsAtAfter(Instant.now());
    }

    @Transactional
    public AlertSilence expireSilence(String id) {
        AlertSilence s = silenceRepo.findById(id).orElseThrow(() -> new BizException(404, "静默不存在"));
        s.setActive(false);
        s.setEndsAt(Instant.now());
        return silenceRepo.save(s);
    }

    @Transactional
    public AlertPostmortem createPostmortem(String alertId, String ticketId, String summary, String rootCause, String actionItems) {
        get(alertId);
        AlertPostmortem pm = AlertPostmortem.builder()
                .alertId(alertId)
                .ticketId(ticketId)
                .summary(summary)
                .rootCause(rootCause)
                .actionItems(actionItems)
                .createdBy(authService.currentUser().getUsername())
                .build();
        AlertPostmortem saved = postmortemRepo.save(pm);
        auditService.record("ALERT_POSTMORTEM", "ALERT", alertId, ticketId, null, summary, "SUCCESS");
        return saved;
    }

    public List<AlertPostmortem> listPostmortems(String alertId) {
        return postmortemRepo.findByAlertIdOrderByCreatedAtDesc(alertId);
    }

    @Transactional
    public AlertEvent claim(String id) {
        AlertEvent e = get(id);
        e.setStatus("CLAIMED");
        e.setClaimedBy(authService.currentUser().getUsername());
        e.setUpdatedAt(Instant.now());
        AlertEvent saved = repo.save(e);
        auditService.record("ALERT_CLAIM", "ALERT", saved.getId(), null, null, saved.getClaimedBy(), "SUCCESS");
        return saved;
    }

    @Transactional
    public AlertEvent close(String id, String note) {
        AlertEvent e = get(id);
        e.setStatus("CLOSED");
        e.setNote(note);
        e.setEndsAt(Instant.now());
        e.setUpdatedAt(Instant.now());
        AlertEvent saved = repo.save(e);
        auditService.record("ALERT_CLOSE", "ALERT", saved.getId(), null, null, note, "SUCCESS");
        return saved;
    }
}
