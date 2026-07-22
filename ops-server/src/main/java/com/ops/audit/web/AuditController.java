package com.ops.audit.web;

import com.ops.audit.model.AuditEvent;
import com.ops.audit.service.AuditService;
import com.ops.common.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/audits")
@RequiredArgsConstructor
public class AuditController {
    private final AuditService auditService;

    @GetMapping
    public ApiResponse<Page<AuditEvent>> search(
            @RequestParam(required = false) String actor,
            @RequestParam(required = false) String ticketId,
            @RequestParam(required = false) String resourceId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(auditService.search(actor, ticketId, resourceId, page, size));
    }
}
