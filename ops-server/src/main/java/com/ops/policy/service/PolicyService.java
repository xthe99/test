package com.ops.policy.service;

import com.ops.auth.service.AuthService;
import com.ops.common.BizException;
import com.ops.common.EnvType;
import com.ops.common.OpsRole;
import com.ops.policy.model.ChangeWindow;
import com.ops.policy.model.FreezeCalendar;
import com.ops.policy.repo.ChangeWindowRepository;
import com.ops.policy.repo.FreezeCalendarRepository;
import com.ops.ticket.model.ChangeType;
import com.ops.ticket.model.TicketState;
import com.ops.ticket.repo.ChangeTicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PolicyService {
    private final ChangeWindowRepository windowRepo;
    private final FreezeCalendarRepository freezeRepo;
    private final ChangeTicketRepository ticketRepo;
    private final AuthService authService;

    private static final List<TicketState> ACTIVE_EXEC = List.of(
            TicketState.QUEUED, TicketState.EXECUTING, TicketState.ROLLING_BACK
    );

    public void assertCanQueue(String serviceId, EnvType env, ChangeType type, boolean freezeExempt, String excludeTicketId) {
        if (env == EnvType.PROD) {
            assertNotFrozen(env, freezeExempt);
            assertInWindow(env, freezeExempt);
            assertStepUpForProd();
        }
        assertMutex(serviceId, env, type, excludeTicketId);
    }

    public void assertCanQueue(String serviceId, EnvType env, ChangeType type, boolean freezeExempt) {
        assertCanQueue(serviceId, env, type, freezeExempt, null);
    }

    public void assertProdWriteAllowed(EnvType env) {
        if (env == EnvType.PROD) {
            assertStepUpForProd();
        }
    }

    public void assertMutex(String serviceId, EnvType env, ChangeType type) {
        assertMutex(serviceId, env, type, null);
    }

    public void assertMutex(String serviceId, EnvType env, ChangeType type, String excludeTicketId) {
        long cnt = ticketRepo.findAll().stream()
                .filter(t -> t.getServiceId().equals(serviceId))
                .filter(t -> t.getEnv() == env)
                .filter(t -> t.getChangeType() == type)
                .filter(t -> ACTIVE_EXEC.contains(t.getState()))
                .filter(t -> excludeTicketId == null || !t.getId().equals(excludeTicketId))
                .count();
        if (cnt > 0) {
            throw new BizException("存在执行中的同类工单，请等待完成: " + type + " @ " + env);
        }
    }

    public void assertNotFrozen(EnvType env, boolean freezeExempt) {
        Instant now = Instant.now();
        for (FreezeCalendar f : freezeRepo.findByEnvAndActiveTrue(env)) {
            if (!now.isBefore(f.getStartAt()) && !now.isAfter(f.getEndAt())) {
                if (!freezeExempt) {
                    throw new BizException("当前处于冻结期: " + f.getName());
                }
            }
        }
    }

    public void assertInWindow(EnvType env, boolean freezeExempt) {
        List<ChangeWindow> windows = windowRepo.findByEnvAndEnabledTrue(env);
        if (windows.isEmpty()) {
            return; // no window configured => allow
        }
        ZonedDateTime now = ZonedDateTime.now(ZoneId.systemDefault());
        DayOfWeek dow = now.getDayOfWeek();
        LocalTime time = now.toLocalTime();
        boolean ok = windows.stream().anyMatch(w ->
                w.getDayOfWeek() == dow
                        && !time.isBefore(w.getStartTime())
                        && !time.isAfter(w.getEndTime()));
        if (!ok && !freezeExempt) {
            throw new BizException("当前不在变更窗口内");
        }
    }

    private void assertStepUpForProd() {
        var user = authService.currentUser().getUser();
        if (!authService.hasFreshStepUp(user, 30 * 60)) {
            throw new BizException(403, "生产写操作需要二次认证，请先调用 /api/auth/step-up");
        }
        if (!authService.hasAnyRole(OpsRole.SRE, OpsRole.DBA, OpsRole.ADMIN, OpsRole.ONCALL)) {
            // developers can submit tickets but queue/exec for prod config still needs elevated roles for execute path
            // approval path separately checks roles
        }
    }

    public List<ChangeWindow> listWindows() {
        return windowRepo.findAll();
    }

    public List<FreezeCalendar> listFreezes() {
        return freezeRepo.findAll();
    }
}
