package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.CmsResourceSlotUpsertRequest;
import com.example.hellokitty.adminconfig.service.CmsResourceService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * CMS 资源位配置接口。
 */
@Tag(name = "后台 CMS 资源位配置")
@RestController
@RequestMapping("/api/admin-config/cms")
public class CmsResourceController {

    private static final Logger log = LoggerFactory.getLogger(CmsResourceController.class);

    private final CmsResourceService cmsResourceService;

    public CmsResourceController(CmsResourceService cmsResourceService) {
        this.cmsResourceService = cmsResourceService;
    }

    @GetMapping("/resources")
    @Operation(summary = "查询 CMS 资源位全量列表", description = "用于后台管理，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-cms-resource-list")
    public ApiResponse<List<CmsResourceSlotView>> listAll(
            @RequestParam(defaultValue = "TICKET") String sceneType,
            @RequestParam(defaultValue = "PURCHASE_HOME") String pageCode
    ) {
        log.info("查询 CMS 资源位全量列表 sceneType={} pageCode={}", sceneType, pageCode);
        return ApiResponse.ok(cmsResourceService.listAll(sceneType, pageCode));
    }

    @GetMapping("/resources/active")
    @Operation(summary = "查询 CMS 资源位可见列表", description = "用于前端展示，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-cms-resource-active-list")
    public ApiResponse<List<CmsResourceSlotView>> listActive(
            @RequestParam(defaultValue = "TICKET") String sceneType,
            @RequestParam(defaultValue = "PURCHASE_HOME") String pageCode
    ) {
        log.info("查询 CMS 资源位可见列表 sceneType={} pageCode={}", sceneType, pageCode);
        return ApiResponse.ok(cmsResourceService.listActive(sceneType, pageCode));
    }

    @GetMapping("/resources/{slotCode}")
    @Operation(summary = "查询单个 CMS 资源位", description = "用于后台编辑，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-cms-resource-detail")
    public ApiResponse<CmsResourceSlotView> detail(@PathVariable String slotCode) {
        log.info("查询 CMS 资源位详情 slotCode={}", slotCode);
        return ApiResponse.ok(cmsResourceService.detail(slotCode));
    }

    @PostMapping("/resources")
    @Operation(summary = "保存 CMS 资源位", description = "新增或更新资源位，保存后刷新 Redis 缓存。")
    @RateLimited(resource = "admin-config-http-cms-resource-upsert")
    public ApiResponse<CmsResourceSlotView> upsert(@Valid @RequestBody CmsResourceSlotUpsertRequest request) {
        log.info("保存 CMS 资源位 sceneType={} pageCode={} slotCode={}",
                request.sceneType(), request.pageCode(), request.slotCode());
        return ApiResponse.ok(cmsResourceService.upsert(request));
    }

    @DeleteMapping("/resources/{slotCode}")
    @Operation(summary = "删除 CMS 资源位", description = "软删除资源位并刷新 Redis 缓存。")
    @RateLimited(resource = "admin-config-http-cms-resource-delete")
    public ApiResponse<Void> delete(@PathVariable String slotCode) {
        log.info("删除 CMS 资源位 slotCode={}", slotCode);
        cmsResourceService.delete(slotCode);
        return ApiResponse.ok(null);
    }
}
