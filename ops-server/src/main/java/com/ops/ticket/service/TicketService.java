package com.ops.ticket.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ops.adapter.AdapterResult;
import com.ops.adapter.bytebase.BytebaseAdapter;
import com.ops.adapter.notify.NotifyAdapter;
import com.ops.audit.service.AuditService;
import com.ops.auth.service.AuthService;
import com.ops.auth.service.RbacService;
import com.ops.cmdb.model.BindingType;
import com.ops.cmdb.model.OpsService;
import com.ops.cmdb.model.ServiceStatus;
import com.ops.cmdb.service.CmdbService;
import com.ops.common.BizException;
import com.ops.common.EnvType;
import com.ops.common.OpsRole;
import com.ops.oncall.service.OncallService;
import com.ops.policy.service.PolicyService;
import com.ops.risk.RiskScoreService;
import com.ops.ticket.executor.ExecutorRouter;
import com.ops.ticket.model.*;
import com.ops.ticket.repo.ChangeTicketRepository;
import com.ops.ticket.repo.TicketExecutionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

@Service
@RequiredArgsConstructor
public class TicketService {
    private final ChangeTicketRepository ticketRepo;
    private final TicketExecutionRepository executionRepo;
    private final TicketStateMachine stateMachine;
    private final PolicyService policyService;
    private final CmdbService cmdbService;
    private final AuthService authService;
    private final AuditService auditService;
    private final ExecutorRouter executorRouter;
    private final BytebaseAdapter bytebaseAdapter;
    private final NotifyAdapter notifyAdapter;
    private final RbacService rbacService;
    private final OncallService oncallService;
    private final RiskScoreService riskScoreService;
    private final ObjectMapper objectMapper;

    private final AtomicInteger seq = new AtomicInteger(1);

    public List<ChangeTicket> listAll() {
        return ticketRepo.findAll();
    }

    public List<ChangeTicket> listByService(String serviceId) {
        return ticketRepo.findByServiceIdOrderByCreatedAtDesc(serviceId);
    }

    public ChangeTicket get(String id) {
        return ticketRepo.findById(id).orElseThrow(() -> new BizException(404, "工单不存在"));
    }

    @Transactional
    public ChangeTicket create(Map<String, Object> body) {
        String serviceId = str(body.get("serviceId"));
        OpsService service = cmdbService.get(serviceId);
        if (service.getStatus() == ServiceStatus.DEPRECATED) {
            throw new BizException("废弃服务禁止新建变更");
        }
        ChangeType type = ChangeType.valueOf(str(body.get("changeType")));
        EnvType env = EnvType.valueOf(str(body.get("env")));
        rbacService.assertCanWrite(serviceId, env);

        // prod write path requires binding for relevant types
        if (env == EnvType.PROD) {
            requireBindingsForType(serviceId, env, type);
        }

        String payload = body.get("payload") instanceof String
                ? body.get("payload").toString()
                : toJson(body.getOrDefault("payload", Map.of()));

        if (type == ChangeType.SQL) {
            try {
                var node = objectMapper.readTree(payload);
                var analysis = bytebaseAdapter.analyze(node.path("sql").asText(""));
                var enriched = objectMapper.createObjectNode();
                enriched.setAll((com.fasterxml.jackson.databind.node.ObjectNode) objectMapper.readTree(payload));
                enriched.set("analysis", objectMapper.valueToTree(analysis));
                payload = objectMapper.writeValueAsString(enriched);
            } catch (Exception e) {
                throw new BizException("SQL payload 无效: " + e.getMessage());
            }
        }

        String prefix = switch (type) {
            case CONFIG -> "CFG";
            case RELEASE -> "REL";
            case SQL -> "SQL";
            case DISCOVERY_OP -> "DIS";
            case ALERT_SILENCE -> "SIL";
            case ALERT_RULE -> "ALR";
        };
        String ticketNo = prefix + "-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-" + String.format("%03d", seq.getAndIncrement());

        ChangeTicket ticket = ChangeTicket.builder()
                .ticketNo(ticketNo)
                .changeType(type)
                .serviceId(serviceId)
                .serviceKey(service.getServiceKey())
                .env(env)
                .riskLevel(body.containsKey("riskLevel") ? RiskLevel.valueOf(str(body.get("riskLevel"))) : RiskLevel.L2)
                .state(TicketState.DRAFT)
                .payloadJson(payload)
                .title(str(body.getOrDefault("title", type + " - " + service.getServiceKey())))
                .rollbackPlan(str(body.getOrDefault("rollbackPlan", "")))
                .freezeExempt(Boolean.parseBoolean(str(body.getOrDefault("freezeExempt", "false"))))
                .createdBy(authService.currentUser().getUsername())
                .build();

        if (env == EnvType.PROD && (ticket.getRollbackPlan() == null || ticket.getRollbackPlan().isBlank())) {
            throw new BizException("生产变更必须填写回滚计划");
        }

        ChangeTicket saved = ticketRepo.save(ticket);
        Map<String, Object> risk = riskScoreService.score(saved);
        saved.setRiskLevel(RiskLevel.valueOf(risk.get("level").toString()));
        saved = ticketRepo.save(saved);
        auditService.record("TICKET_CREATE", "TICKET", saved.getId(), saved.getId(), null, toJson(saved), "SUCCESS");
        return saved;
    }

    @Transactional
    public ChangeTicket submit(String id) {
        ChangeTicket t = get(id);
        stateMachine.assertTransition(t.getState(), TicketState.PENDING_APPROVAL);
        t.setState(TicketState.PENDING_APPROVAL);
        ChangeTicket saved = ticketRepo.save(t);
        OpsService svc = cmdbService.get(saved.getServiceId());
        String group = svc.getOncallGroup() == null || svc.getOncallGroup().isBlank() ? "amp-oncall" : svc.getOncallGroup();
        oncallService.notifyGroup(group, "待审批工单 " + saved.getTicketNo(), "/tickets");
        auditService.record("TICKET_SUBMIT", "TICKET", saved.getId(), saved.getId(), null, saved.getState().name(), "SUCCESS");
        return saved;
    }

    @Transactional
    public ChangeTicket approve(String id) {
        ChangeTicket t = get(id);
        assertApprover(t);
        rbacService.assertCanApprove(t.getServiceId(), t.getEnv());
        stateMachine.assertTransition(t.getState(), TicketState.APPROVED);
        t.setState(TicketState.APPROVED);
        t.setApprover(authService.currentUser().getUsername());
        ChangeTicket saved = ticketRepo.save(t);
        auditService.record("TICKET_APPROVE", "TICKET", saved.getId(), saved.getId(), null, saved.getApprover(), "SUCCESS");
        return saved;
    }

    @Transactional
    public ChangeTicket reject(String id, String reason) {
        ChangeTicket t = get(id);
        assertApprover(t);
        stateMachine.assertTransition(t.getState(), TicketState.REJECTED);
        t.setState(TicketState.REJECTED);
        t.setRejectReason(reason);
        ChangeTicket saved = ticketRepo.save(t);
        auditService.record("TICKET_REJECT", "TICKET", saved.getId(), saved.getId(), null, reason, "SUCCESS");
        return saved;
    }

    @Transactional
    public ChangeTicket withdraw(String id) {
        ChangeTicket t = get(id);
        TicketState target = TicketState.CANCELLED;
        stateMachine.assertTransition(t.getState(), target);
        t.setState(target);
        ChangeTicket saved = ticketRepo.save(t);
        auditService.record("TICKET_WITHDRAW", "TICKET", saved.getId(), saved.getId(), null, null, "SUCCESS");
        return saved;
    }

    @Transactional
    public ChangeTicket queue(String id) {
        ChangeTicket t = get(id);
        stateMachine.assertTransition(t.getState(), TicketState.QUEUED);
        policyService.assertCanQueue(t.getServiceId(), t.getEnv(), t.getChangeType(), t.isFreezeExempt(), t.getId());
        if (t.getEnv() == EnvType.PROD) {
            requireBindingsForType(t.getServiceId(), t.getEnv(), t.getChangeType());
        }
        t.setState(TicketState.QUEUED);
        ChangeTicket saved = ticketRepo.save(t);
        auditService.record("TICKET_QUEUE", "TICKET", saved.getId(), saved.getId(), null, null, "SUCCESS");
        return saved;
    }

    @Transactional
    public ChangeTicket execute(String id) {
        ChangeTicket t = get(id);
        if (t.getState() == TicketState.FAILED) {
            stateMachine.assertTransition(t.getState(), TicketState.EXECUTING);
        } else {
            stateMachine.assertTransition(t.getState(), TicketState.EXECUTING);
        }
        policyService.assertMutex(t.getServiceId(), t.getEnv(), t.getChangeType(), t.getId());
        policyService.assertProdWriteAllowed(t.getEnv());
        rbacService.assertCanWrite(t.getServiceId(), t.getEnv());

        t.setExecutionAttempt(t.getExecutionAttempt() + 1);
        t.setIdempotencyKey(t.getId() + ":" + t.getExecutionAttempt());
        t.setState(TicketState.EXECUTING);
        ticketRepo.save(t);

        // idempotent replay
        var existing = executionRepo.findByIdempotencyKey(t.getIdempotencyKey());
        if (existing.isPresent() && "SUCCESS".equals(existing.get().getStatus())) {
            t.setState(TicketState.SUCCEEDED);
            t.setExternalRef(existing.get().getExternalId());
            return ticketRepo.save(t);
        }

        TicketExecution exec = TicketExecution.builder()
                .ticketId(t.getId())
                .attempt(t.getExecutionAttempt())
                .idempotencyKey(t.getIdempotencyKey())
                .status("RUNNING")
                .requestJson(t.getPayloadJson())
                .startedAt(Instant.now())
                .build();
        executionRepo.save(exec);

        AdapterResult result = executorRouter.execute(t);
        exec.setFinishedAt(Instant.now());
        exec.setResponseJson(result.getResponseJson());
        exec.setExternalId(result.getExternalId());
        exec.setStatus(result.isSuccess() ? "SUCCESS" : "FAILED");
        executionRepo.save(exec);

        if (result.isSuccess()) {
            t.setState(TicketState.SUCCEEDED);
            t.setExternalRef(result.getExternalId());
            t.setLastError(null);
        } else {
            t.setState(TicketState.FAILED);
            t.setLastError(result.getMessage());
        }
        ChangeTicket saved = ticketRepo.save(t);
        auditService.record("TICKET_EXECUTE", "TICKET", saved.getId(), saved.getId(),
                null, result.getResponseJson(), result.isSuccess() ? "SUCCESS" : "FAILED");
        notifyAdapter.send("im", "工单执行" + (result.isSuccess() ? "成功" : "失败"),
                saved.getTicketNo() + " " + saved.getState());
        return saved;
    }

    @Transactional
    public ChangeTicket close(String id) {
        ChangeTicket t = get(id);
        stateMachine.assertTransition(t.getState(), TicketState.CLOSED);
        t.setState(TicketState.CLOSED);
        t.setClosedAt(Instant.now());
        ChangeTicket saved = ticketRepo.save(t);
        auditService.record("TICKET_CLOSE", "TICKET", saved.getId(), saved.getId(), null, null, "SUCCESS");
        return saved;
    }

    @Transactional
    public ChangeTicket revise(String id) {
        ChangeTicket t = get(id);
        stateMachine.assertTransition(t.getState(), TicketState.DRAFT);
        t.setState(TicketState.DRAFT);
        return ticketRepo.save(t);
    }

    private void assertApprover(ChangeTicket t) {
        if (t.getChangeType() == ChangeType.SQL) {
            if (!authService.hasAnyRole(OpsRole.DBA, OpsRole.SRE, OpsRole.ADMIN)) {
                throw new BizException(403, "SQL 工单需要 DBA/SRE 审批");
            }
        } else if (!authService.hasAnyRole(OpsRole.SRE, OpsRole.ADMIN, OpsRole.ONCALL)) {
            throw new BizException(403, "需要 SRE/ADMIN 审批");
        }
    }

    private void requireBindingsForType(String serviceId, EnvType env, ChangeType type) {
        switch (type) {
            case CONFIG -> cmdbService.requireBinding(serviceId, env, BindingType.NACOS_CONFIG);
            case DISCOVERY_OP -> cmdbService.requireBinding(serviceId, env, BindingType.NACOS_NAMING);
            case SQL -> cmdbService.requireBinding(serviceId, env, BindingType.BYTEBASE_DB);
            case RELEASE -> cmdbService.requireBinding(serviceId, env, BindingType.ARGO_APP);
            default -> {
            }
        }
    }

    private String str(Object o) {
        return o == null ? "" : o.toString();
    }

    private String toJson(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }
}
