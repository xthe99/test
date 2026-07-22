package com.ops.overview.web;

import com.ops.adapter.AdapterRegistry;
import com.ops.alert.repo.AlertEventRepository;
import com.ops.auth.sso.SsoService;
import com.ops.cmdb.repo.OpsServiceRepository;
import com.ops.common.ApiResponse;
import com.ops.ticket.model.TicketState;
import com.ops.ticket.repo.ChangeTicketRepository;
import com.ops.vault.VaultSecretService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/overview")
@RequiredArgsConstructor
public class OverviewController {
    private final OpsServiceRepository serviceRepo;
    private final ChangeTicketRepository ticketRepo;
    private final AlertEventRepository alertRepo;
    private final AdapterRegistry adapterRegistry;
    private final VaultSecretService vaultSecretService;
    private final SsoService ssoService;

    @GetMapping
    public ApiResponse<Map<String, Object>> overview() {
        Map<String, Object> data = new HashMap<>();
        data.put("serviceCount", serviceRepo.count());
        data.put("pendingApproval", ticketRepo.countByState(TicketState.PENDING_APPROVAL));
        data.put("failedTickets", ticketRepo.countByState(TicketState.FAILED));
        data.put("openAlerts", alertRepo.countByStatus("FIRING") + alertRepo.countByStatus("CLAIMED"));
        data.put("adapters", adapterRegistry.healthAll());
        data.put("vault", vaultSecretService.health());
        data.put("sso", ssoService.status());
        return ApiResponse.ok(data);
    }
}
