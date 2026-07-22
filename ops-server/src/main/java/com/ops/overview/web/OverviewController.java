package com.ops.overview.web;

import com.ops.adapter.AdapterRegistry;
import com.ops.alert.repo.AlertEventRepository;
import com.ops.cmdb.repo.OpsServiceRepository;
import com.ops.common.ApiResponse;
import com.ops.ticket.model.TicketState;
import com.ops.ticket.repo.ChangeTicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/overview")
@RequiredArgsConstructor
public class OverviewController {
    private final OpsServiceRepository serviceRepo;
    private final ChangeTicketRepository ticketRepo;
    private final AlertEventRepository alertRepo;
    private final AdapterRegistry adapterRegistry;

    @GetMapping
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(Map.of(
                "serviceCount", serviceRepo.count(),
                "pendingApproval", ticketRepo.countByState(TicketState.PENDING_APPROVAL),
                "failedTickets", ticketRepo.countByState(TicketState.FAILED),
                "openAlerts", alertRepo.countByStatus("FIRING") + alertRepo.countByStatus("CLAIMED"),
                "adapters", adapterRegistry.healthAll()
        ));
    }
}
