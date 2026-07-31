package com.ops.policy.web;

import com.ops.common.ApiResponse;
import com.ops.policy.service.RiskScoreService;
import com.ops.ticket.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/risk")
@RequiredArgsConstructor
public class RiskController {
    private final RiskScoreService riskScoreService;
    private final TicketService ticketService;

    @GetMapping("/tickets/{id}")
    public ApiResponse<Map<String, Object>> score(@PathVariable String id) {
        return ApiResponse.ok(riskScoreService.score(ticketService.get(id)));
    }
}
