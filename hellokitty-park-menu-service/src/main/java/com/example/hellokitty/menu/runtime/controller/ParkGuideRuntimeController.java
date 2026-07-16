package com.example.hellokitty.menu.runtime.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.content.ParkGuidePageView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.menu.runtime.content.ParkGuideRuntimeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 园区导览运行态只读接口。
 */
@Tag(name = "内容运行态园区导览接口")
@RestController
@RequestMapping("/api/menu/runtime/content")
public class ParkGuideRuntimeController {

    private static final Logger log = LoggerFactory.getLogger(ParkGuideRuntimeController.class);

    private final ParkGuideRuntimeService parkGuideRuntimeService;

    public ParkGuideRuntimeController(ParkGuideRuntimeService parkGuideRuntimeService) {
        this.parkGuideRuntimeService = parkGuideRuntimeService;
    }

    @GetMapping("/park-guide")
    @Operation(summary = "查询园区导览页模型", description = "BFF 使用。优先读取小程序广告位 park_guide，无广告时兼容旧 CMS parkGuide 内容配置。")
    @RateLimited(resource = "content-runtime-http-park-guide")
    public ApiResponse<ParkGuidePageView> parkGuide() {
        log.info("content.runtime.park-guide");
        return ApiResponse.ok(parkGuideRuntimeService.page());
    }
}
