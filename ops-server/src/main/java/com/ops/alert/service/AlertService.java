package com.ops.alert.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.alert.model.AlertEvent;
import com.ops.alert.repo.AlertEventRepository;
import com.ops.audit.service.AuditService;
import com.ops.auth.service.AuthService;
import com.ops.cmdb.repo.OpsServiceRepository;
import com.ops.common.BizException;
import com.ops.oncall.service.OncallService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AlertService {
    private final AlertEventRepository repo;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;
    private final AuthService authService;
    private final OncallService oncallService;
    private final OpsServiceRepository serviceRepository;

    public List<AlertEvent> listOpen() {
        return repo.findByStatusInOrderByUpdatedAtDesc(List.of("FIRING", "CLAIMED"));
    }

    public List<AlertEvent> listByService(String serviceKey) {
        return repo.findByServiceKeyOrderByUpdatedAtDesc(serviceKey);
    }

    public AlertEvent get(String id) {
        return repo.findById(id).orElseThrow(() -> new BizException(404, "告警不存在"));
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
