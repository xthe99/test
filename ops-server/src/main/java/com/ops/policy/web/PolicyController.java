package com.ops.policy.web;

import com.ops.common.ApiResponse;
import com.ops.policy.model.ChangeWindow;
import com.ops.policy.model.FreezeCalendar;
import com.ops.policy.service.PolicyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/policy")
@RequiredArgsConstructor
public class PolicyController {
    private final PolicyService policyService;

    @GetMapping
    public ApiResponse<Map<String, Object>> all() {
        return ApiResponse.ok(Map.of(
                "windows", policyService.listWindows(),
                "freezes", policyService.listFreezes()
        ));
    }

    @GetMapping("/windows")
    public ApiResponse<List<ChangeWindow>> windows() {
        return ApiResponse.ok(policyService.listWindows());
    }

    @GetMapping("/freezes")
    public ApiResponse<List<FreezeCalendar>> freezes() {
        return ApiResponse.ok(policyService.listFreezes());
    }
}
