package com.ops.alert.web;

import com.ops.alert.model.AlertEvent;
import com.ops.alert.service.AlertService;
import com.ops.common.ApiResponse;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertController {
    private final AlertService alertService;

    @GetMapping
    public ApiResponse<List<AlertEvent>> list(@RequestParam(required = false) String serviceKey) {
        if (serviceKey != null && !serviceKey.isBlank()) {
            return ApiResponse.ok(alertService.listByService(serviceKey));
        }
        return ApiResponse.ok(alertService.listOpen());
    }

    @PostMapping("/webhook")
    public ApiResponse<Void> webhook(@RequestBody Map<String, Object> body) {
        alertService.ingestWebhook(body);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/claim")
    public ApiResponse<AlertEvent> claim(@PathVariable String id) {
        return ApiResponse.ok(alertService.claim(id));
    }

    @PostMapping("/{id}/close")
    public ApiResponse<AlertEvent> close(@PathVariable String id, @RequestBody(required = false) NoteReq req) {
        return ApiResponse.ok(alertService.close(id, req == null ? "" : req.getNote()));
    }

    @Data
    public static class NoteReq {
        private String note;
    }
}
