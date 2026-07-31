package com.ops.overview.service;

import com.ops.adapter.AdapterRegistry;
import com.ops.alert.repo.AlertEventRepository;
import com.ops.auth.sso.SsoService;
import com.ops.cmdb.repo.OpsServiceRepository;
import com.ops.ticket.model.TicketState;
import com.ops.ticket.repo.ChangeTicketRepository;
import com.ops.vault.VaultSecretService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OverviewService {
    private final OpsServiceRepository serviceRepo;
    private final ChangeTicketRepository ticketRepo;
    private final AlertEventRepository alertRepo;
    private final AdapterRegistry adapterRegistry;
    private final VaultSecretService vaultSecretService;
    private final SsoService ssoService;

    public Map<String, Object> snapshot() {
        Map<String, Object> data = new HashMap<>();
        data.put("serviceCount", serviceRepo.count());
        data.put("pendingApproval", ticketRepo.countByState(TicketState.PENDING_APPROVAL));
        data.put("failedTickets", ticketRepo.countByState(TicketState.FAILED));
        data.put("openAlerts", alertRepo.countByStatus("FIRING") + alertRepo.countByStatus("CLAIMED"));
        data.put("adapters", adapterRegistry.healthAll());
        data.put("vault", vaultSecretService.health());
        data.put("sso", ssoService.status());
        return data;
    }
}
