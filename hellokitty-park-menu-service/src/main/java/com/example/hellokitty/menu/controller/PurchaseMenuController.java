package com.example.hellokitty.menu.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.purchase.PurchaseMenuItemView;
import com.example.hellokitty.menu.service.PurchaseMenuService;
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
 * 购票列表对 BFF 暴露的内部接口。
 */
@Tag(name = "购票列表接口", description = "购票列表和票种详情")
@RestController
@RequestMapping("/api/menu/purchase")
public class PurchaseMenuController {

    private static final Logger log = LoggerFactory.getLogger(PurchaseMenuController.class);

    private final PurchaseMenuService purchaseMenuService;

    public PurchaseMenuController(PurchaseMenuService purchaseMenuService) {
        this.purchaseMenuService = purchaseMenuService;
    }

    @GetMapping("/list")
    @Operation(summary = "查询购票列表", description = "Redis 先查，未命中再查 PostgreSQL，并回填缓存。")
    public ApiResponse<List<PurchaseMenuItemView>> list(
            @RequestParam(defaultValue = "TICKET") String sceneType
    ) {
        log.info("menu.purchase.list sceneType={}", sceneType);
        return ApiResponse.ok(purchaseMenuService.list(sceneType));
    }

    @GetMapping("/{menuNo}")
    @Operation(summary = "查询购票详情", description = "Redis 先查，未命中再查 PostgreSQL，并回填缓存。")
    public ApiResponse<PurchaseMenuItemView> detail(@PathVariable String menuNo) {
        log.info("menu.purchase.detail menuNo={}", menuNo);
        return ApiResponse.ok(purchaseMenuService.detail(menuNo));
    }
}
