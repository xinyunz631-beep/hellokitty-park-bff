package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.PurchaseMenuUpsertRequest;
import com.example.hellokitty.adminconfig.service.PurchaseMenuConfigService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.purchase.PurchaseMenuItemView;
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
 * 控制台购票列表配置接口。
 */
@Tag(name = "后台购票列表配置")
@RestController
@RequestMapping("/api/admin-config/purchase")
public class PurchaseMenuConfigController {

    private static final Logger log = LoggerFactory.getLogger(PurchaseMenuConfigController.class);

    private final PurchaseMenuConfigService purchaseMenuConfigService;

    public PurchaseMenuConfigController(PurchaseMenuConfigService purchaseMenuConfigService) {
        this.purchaseMenuConfigService = purchaseMenuConfigService;
    }

    @GetMapping("/menus")
    @Operation(summary = "查询购票列表配置", description = "控制台配置购买列表使用，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-purchase-menu-list")
    public ApiResponse<List<PurchaseMenuItemView>> list(
            @RequestParam(defaultValue = "TICKET") String sceneType
    ) {
        log.info("查询购票列表配置 sceneType={}", sceneType);
        return ApiResponse.ok(purchaseMenuConfigService.list(sceneType));
    }

    @GetMapping("/menus/{menuNo}")
    @Operation(summary = "查询购票列表配置详情", description = "控制台编辑购买列表使用，Redis 先查，未命中再查 PostgreSQL。")
    @RateLimited(resource = "admin-config-http-purchase-menu-detail")
    public ApiResponse<PurchaseMenuItemView> detail(@PathVariable String menuNo) {
        log.info("查询购票列表配置详情 menuNo={}", menuNo);
        return ApiResponse.ok(purchaseMenuConfigService.detail(menuNo));
    }

    @PostMapping("/menus")
    @Operation(summary = "保存购票列表配置", description = "新增或更新购买列表项，保存后刷新 Redis 缓存。")
    @RateLimited(resource = "admin-config-http-purchase-menu-upsert")
    public ApiResponse<PurchaseMenuItemView> upsert(@Valid @RequestBody PurchaseMenuUpsertRequest request) {
        log.info("保存购票列表配置 menuNo={} sceneType={}", request.menuNo(), request.sceneType());
        return ApiResponse.ok(purchaseMenuConfigService.upsert(request));
    }

    @DeleteMapping("/menus/{menuNo}")
    @Operation(summary = "删除购票列表配置", description = "软删除购买列表项并刷新 Redis 缓存。")
    @RateLimited(resource = "admin-config-http-purchase-menu-delete")
    public ApiResponse<Void> delete(@PathVariable String menuNo) {
        log.info("删除购票列表配置 menuNo={}", menuNo);
        purchaseMenuConfigService.delete(menuNo);
        return ApiResponse.ok(null);
    }
}
