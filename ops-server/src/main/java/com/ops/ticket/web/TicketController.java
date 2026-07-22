package com.ops.ticket.web;

import com.ops.common.ApiResponse;
import com.ops.ticket.model.ChangeTicket;
import com.ops.ticket.service.TicketService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {
    private final TicketService ticketService;

    @GetMapping
    public ApiResponse<List<ChangeTicket>> list(@RequestParam(required = false) String serviceId) {
        if (serviceId != null && !serviceId.isBlank()) {
            return ApiResponse.ok(ticketService.listByService(serviceId));
        }
        return ApiResponse.ok(ticketService.listAll());
    }

    @GetMapping("/{id}")
    public ApiResponse<ChangeTicket> get(@PathVariable String id) {
        return ApiResponse.ok(ticketService.get(id));
    }

    @PostMapping
    public ApiResponse<ChangeTicket> create(@RequestBody Map<String, Object> body) {
        return ApiResponse.ok(ticketService.create(body));
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<ChangeTicket> submit(@PathVariable String id) {
        return ApiResponse.ok(ticketService.submit(id));
    }

    @PostMapping("/{id}/approve")
    public ApiResponse<ChangeTicket> approve(@PathVariable String id) {
        return ApiResponse.ok(ticketService.approve(id));
    }

    @PostMapping("/{id}/reject")
    public ApiResponse<ChangeTicket> reject(@PathVariable String id, @RequestBody(required = false) ReasonReq req) {
        return ApiResponse.ok(ticketService.reject(id, req == null ? "" : req.getReason()));
    }

    @PostMapping("/{id}/withdraw")
    public ApiResponse<ChangeTicket> withdraw(@PathVariable String id) {
        return ApiResponse.ok(ticketService.withdraw(id));
    }

    @PostMapping("/{id}/queue")
    public ApiResponse<ChangeTicket> queue(@PathVariable String id) {
        return ApiResponse.ok(ticketService.queue(id));
    }

    @PostMapping("/{id}/execute")
    public ApiResponse<ChangeTicket> execute(@PathVariable String id) {
        return ApiResponse.ok(ticketService.execute(id));
    }

    @PostMapping("/{id}/close")
    public ApiResponse<ChangeTicket> close(@PathVariable String id) {
        return ApiResponse.ok(ticketService.close(id));
    }

    @PostMapping("/{id}/revise")
    public ApiResponse<ChangeTicket> revise(@PathVariable String id) {
        return ApiResponse.ok(ticketService.revise(id));
    }

    @Data
    public static class ReasonReq {
        private String reason;
    }
}
