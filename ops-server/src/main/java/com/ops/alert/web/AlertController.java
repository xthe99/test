package com.ops.alert.web;

import com.ops.alert.model.AlertEvent;
import com.ops.alert.model.AlertPostmortem;
import com.ops.alert.model.AlertSilence;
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

    @GetMapping("/rules/link")
    public ApiResponse<Map<String, Object>> rules(@RequestParam(required = false) String serviceKey) {
        return ApiResponse.ok(alertService.ruleDeepLink(serviceKey));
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

    @GetMapping("/silences")
    public ApiResponse<List<AlertSilence>> silences() {
        return ApiResponse.ok(alertService.listSilences());
    }

    @PostMapping("/silences")
    public ApiResponse<AlertSilence> createSilence(@RequestBody SilenceReq req) {
        return ApiResponse.ok(alertService.createSilence(req.getServiceKey(), req.getMatcher(),
                req.getReason(), req.getMinutes() == null ? 30 : req.getMinutes()));
    }

    @PostMapping("/silences/{id}/expire")
    public ApiResponse<AlertSilence> expire(@PathVariable String id) {
        return ApiResponse.ok(alertService.expireSilence(id));
    }

    @PostMapping("/{id}/postmortem")
    public ApiResponse<AlertPostmortem> postmortem(@PathVariable String id, @RequestBody PostmortemReq req) {
        return ApiResponse.ok(alertService.createPostmortem(id, req.getTicketId(), req.getSummary(),
                req.getRootCause(), req.getActionItems()));
    }

    @GetMapping("/{id}/postmortem")
    public ApiResponse<List<AlertPostmortem>> listPm(@PathVariable String id) {
        return ApiResponse.ok(alertService.listPostmortems(id));
    }

    @Data
    public static class NoteReq {
        private String note;
    }

    @Data
    public static class SilenceReq {
        private String serviceKey;
        private String matcher;
        private String reason;
        private Long minutes;
    }

    @Data
    public static class PostmortemReq {
        private String ticketId;
        private String summary;
        private String rootCause;
        private String actionItems;
    }
}
