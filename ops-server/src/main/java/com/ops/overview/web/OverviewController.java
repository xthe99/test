package com.ops.overview.web;

import com.ops.common.ApiResponse;
import com.ops.overview.service.OverviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/overview")
@RequiredArgsConstructor
public class OverviewController {
    private final OverviewService overviewService;

    @GetMapping
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(overviewService.snapshot());
    }
}
