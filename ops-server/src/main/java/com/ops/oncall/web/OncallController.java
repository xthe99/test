package com.ops.oncall.web;

import com.ops.common.ApiResponse;
import com.ops.oncall.model.OncallSchedule;
import com.ops.oncall.service.OncallService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/oncall")
@RequiredArgsConstructor
public class OncallController {
    private final OncallService oncallService;

    @GetMapping
    public ApiResponse<List<OncallSchedule>> list() {
        return ApiResponse.ok(oncallService.list());
    }

    @PostMapping
    public ApiResponse<OncallSchedule> upsert(@RequestBody OncallSchedule body) {
        return ApiResponse.ok(oncallService.upsert(body));
    }
}
