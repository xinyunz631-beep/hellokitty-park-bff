package com.example.hellokitty.menu.runtime.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.menu.runtime.cms.CmsResourceRuntimeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CMS 资源位运行态只读接口。
 */
@Tag(name = "内容运行态 CMS 资源位接口")
@RestController
@RequestMapping("/api/menu/runtime/cms")
public class CmsResourceRuntimeController {

    private static final Logger log = LoggerFactory.getLogger(CmsResourceRuntimeController.class);

    private final CmsResourceRuntimeService cmsResourceRuntimeService;

    public CmsResourceRuntimeController(CmsResourceRuntimeService cmsResourceRuntimeService) {
        this.cmsResourceRuntimeService = cmsResourceRuntimeService;
    }

    @GetMapping("/resources/active")
    @Operation(summary = "查询 CMS 资源位可见列表", description = "BFF 使用，只返回启用且处于有效期内的资源位。")
    @RateLimited(resource = "content-runtime-http-cms-resource-active-list")
    public ApiResponse<List<CmsResourceSlotView>> active(
            @RequestParam String sceneType,
            @RequestParam String pageCode
    ) {
        log.info("content.runtime.cms.active sceneType={} pageCode={}", sceneType, pageCode);
        return ApiResponse.ok(cmsResourceRuntimeService.listActive(sceneType, pageCode));
    }

    @GetMapping("/resources/{slotCode}")
    @Operation(summary = "查询单个 CMS 资源位", description = "BFF 使用，按资源位编码读取运行态配置。")
    @RateLimited(resource = "content-runtime-http-cms-resource-detail")
    public ApiResponse<CmsResourceSlotView> detail(@PathVariable String slotCode) {
        log.info("content.runtime.cms.detail slotCode={}", slotCode);
        return ApiResponse.ok(cmsResourceRuntimeService.detail(slotCode));
    }
}
