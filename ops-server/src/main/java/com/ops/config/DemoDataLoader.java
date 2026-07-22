package com.ops.config;

import com.ops.adapter.nacos.NacosAdapter;
import com.ops.alert.model.AlertEvent;
import com.ops.alert.repo.AlertEventRepository;
import com.ops.auth.model.UserAccount;
import com.ops.auth.repo.UserAccountRepository;
import com.ops.cmdb.model.BindingType;
import com.ops.cmdb.model.OpsService;
import com.ops.cmdb.model.ServiceStatus;
import com.ops.cmdb.repo.OpsServiceRepository;
import com.ops.cmdb.service.CmdbService;
import com.ops.common.EnvType;
import com.ops.common.OpsRole;
import com.ops.policy.model.ChangeWindow;
import com.ops.policy.repo.ChangeWindowRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class DemoDataLoader implements CommandLineRunner {
    private final UserAccountRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final CmdbService cmdbService;
    private final OpsServiceRepository serviceRepo;
    private final NacosAdapter nacosAdapter;
    private final ChangeWindowRepository windowRepo;
    private final AlertEventRepository alertRepo;

    @Override
    public void run(String... args) {
        nacosAdapter.seedDemoData();
        if (userRepo.count() == 0) {
            userRepo.save(user("admin", "管理员", EnumSet.of(OpsRole.ADMIN)));
            userRepo.save(user("sre", "运维", EnumSet.of(OpsRole.SRE, OpsRole.ONCALL)));
            userRepo.save(user("dev", "研发", EnumSet.of(OpsRole.DEVELOPER)));
            userRepo.save(user("dba", "DBA", EnumSet.of(OpsRole.DBA)));
            userRepo.save(user("auditor", "审计", EnumSet.of(OpsRole.AUDITOR)));
        }
        if (serviceRepo.count() == 0) {
            OpsService merchant = serviceRepo.save(OpsService.builder()
                    .serviceKey("amp-merchant")
                    .displayName("AMP Merchant")
                    .owners("dev,sre")
                    .oncallGroup("amp-oncall")
                    .repo("amp/amp-merchant")
                    .artifact("amp-merchant")
                    .healthPath("/actuator/health")
                    .labelsJson("{\"team\":\"amp\",\"tier\":\"p0\"}")
                    .expectedReplicas(2)
                    .status(ServiceStatus.ACTIVE)
                    .build());
            OpsService gateway = serviceRepo.save(OpsService.builder()
                    .serviceKey("amp-gateway")
                    .displayName("AMP Gateway")
                    .owners("sre")
                    .oncallGroup("amp-oncall")
                    .repo("amp/amp-gateway")
                    .artifact("amp-gateway")
                    .healthPath("/actuator/health")
                    .labelsJson("{\"team\":\"amp\",\"tier\":\"p0\"}")
                    .expectedReplicas(1)
                    .status(ServiceStatus.ACTIVE)
                    .build());

            for (EnvType env : new EnvType[]{EnvType.DEV, EnvType.PROD}) {
                cmdbService.upsertBinding(merchant.getId(), env, BindingType.NACOS_CONFIG,
                        "{\"namespace\":\"amp\",\"group\":\"DEFAULT_GROUP\",\"dataIds\":[\"amp-merchant.yaml\"]}");
                cmdbService.upsertBinding(merchant.getId(), env, BindingType.NACOS_NAMING,
                        "{\"namespace\":\"amp\",\"serviceName\":\"amp-merchant\"}");
                cmdbService.upsertBinding(merchant.getId(), env, BindingType.BYTEBASE_DB,
                        "{\"project\":\"amp\",\"instance\":\"mysql-" + env.name().toLowerCase() + "\",\"database\":\"amp_merchant\"}");
                cmdbService.upsertBinding(merchant.getId(), env, BindingType.GRAFANA_UID,
                        "{\"uid\":\"amp-merchant\",\"url\":\"https://grafana.example/d/amp-merchant\"}");
                if (env == EnvType.PROD) {
                    cmdbService.upsertBinding(merchant.getId(), env, BindingType.ARGO_APP,
                            "{\"appName\":\"amp-merchant\",\"project\":\"amp\"}");
                }
                cmdbService.upsertBinding(gateway.getId(), env, BindingType.NACOS_CONFIG,
                        "{\"namespace\":\"amp\",\"group\":\"DEFAULT_GROUP\",\"dataIds\":[\"amp-gateway.yaml\"]}");
                cmdbService.upsertBinding(gateway.getId(), env, BindingType.NACOS_NAMING,
                        "{\"namespace\":\"amp\",\"serviceName\":\"amp-gateway\"}");
            }
        }
        if (windowRepo.count() == 0) {
            // wide window for demo usability on weekdays
            for (DayOfWeek d : DayOfWeek.values()) {
                if (d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY) continue;
                windowRepo.save(ChangeWindow.builder()
                        .env(EnvType.PROD)
                        .dayOfWeek(d)
                        .startTime(LocalTime.of(0, 0))
                        .endTime(LocalTime.of(23, 59))
                        .enabled(true)
                        .name("prod-weekday")
                        .build());
            }
        }
        if (alertRepo.count() == 0) {
            alertRepo.save(AlertEvent.builder()
                    .fingerprint("demo-1")
                    .alertName("HighErrorRate")
                    .severity("critical")
                    .serviceKey("amp-merchant")
                    .status("FIRING")
                    .labelsJson("{\"alertname\":\"HighErrorRate\",\"service\":\"amp-merchant\",\"severity\":\"critical\"}")
                    .annotationsJson("{\"summary\":\"error rate > 1%\"}")
                    .startsAt(Instant.now())
                    .updatedAt(Instant.now())
                    .build());
        }
    }

    private UserAccount user(String username, String display, Set<OpsRole> roles) {
        return UserAccount.builder()
                .username(username)
                .displayName(display)
                .passwordHash(passwordEncoder.encode("ops123"))
                .roles(roles)
                .enabled(true)
                .build();
    }
}
