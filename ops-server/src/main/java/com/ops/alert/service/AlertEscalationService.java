package com.ops.alert.service;

import com.ops.alert.model.AlertEvent;
import com.ops.alert.repo.AlertEventRepository;
import com.ops.cmdb.repo.OpsServiceRepository;
import com.ops.oncall.service.OncallService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AlertEscalationService {
    private static final Logger log = LoggerFactory.getLogger(AlertEscalationService.class);

    private final AlertEventRepository alertRepo;
    private final OncallService oncallService;
    private final OpsServiceRepository serviceRepository;

    @Value("${ops.alert.escalate-after-minutes:15}")
    private long escalateAfterMinutes;

    @Scheduled(fixedDelayString = "${ops.alert.escalate-scan-ms:60000}")
    @Transactional
    public void scan() {
        Instant threshold = Instant.now().minus(escalateAfterMinutes, ChronoUnit.MINUTES);
        List<AlertEvent> firing = alertRepo.findByStatusInOrderByUpdatedAtDesc(List.of("FIRING"));
        for (AlertEvent e : firing) {
            if (e.getStartsAt() == null || e.getStartsAt().isAfter(threshold)) continue;
            if ("critical".equalsIgnoreCase(e.getSeverity()) || "P1".equalsIgnoreCase(e.getSeverity())) {
                String group = serviceRepository.findByServiceKey(e.getServiceKey())
                        .map(s -> s.getOncallGroup() == null || s.getOncallGroup().isBlank() ? "amp-oncall" : s.getOncallGroup())
                        .orElse("amp-oncall");
                oncallService.notifyGroup(group,
                        "P1 升级: " + e.getAlertName() + " 超过 " + escalateAfterMinutes + " 分钟未认领",
                        "/alerts");
                e.setNote((e.getNote() == null ? "" : e.getNote() + " | ") + "ESCALATED@" + Instant.now());
                e.setUpdatedAt(Instant.now());
                alertRepo.save(e);
                log.warn("Escalated alert {} service={}", e.getAlertName(), e.getServiceKey());
            }
        }
    }
}
