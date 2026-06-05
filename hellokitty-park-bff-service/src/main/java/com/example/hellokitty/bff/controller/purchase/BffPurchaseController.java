package com.example.hellokitty.bff.controller.purchase;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.client.MenuClient;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.purchase.CmsResourceSlotView;
import com.example.hellokitty.common.purchase.PurchaseMenuItemView;
import com.example.hellokitty.common.ratelimit.RateLimited;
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
 * 小程序购票页面聚合接口。
 */
@Tag(name = "BFF 购票接口", description = "小程序购票列表和页面资源位聚合入口")
@RestController
@RequestMapping("/api/bff/purchase")
public class BffPurchaseController {

    private static final Logger log = LoggerFactory.getLogger(BffPurchaseController.class);

    private static final String DEFAULT_SCENE_TYPE = "TICKET";
    private static final String DEFAULT_PAGE_CODE = "PURCHASE_HOME";

    private final MenuClient menuClient;
    private final AdminConfigClient adminConfigClient;

    public BffPurchaseController(MenuClient menuClient, AdminConfigClient adminConfigClient) {
        this.menuClient = menuClient;
        this.adminConfigClient = adminConfigClient;
    }

    @GetMapping("/menus")
    @Operation(summary = "查询购票列表", description = "BFF 通过 menu-service 获取购票列表，底层先查 Redis，未命中再查数据库。")
    @RateLimited(resource = "bff-purchase-menus")
    public ApiResponse<List<PurchaseMenuItemView>> menus(
            @RequestParam(defaultValue = DEFAULT_SCENE_TYPE) String sceneType
    ) {
        log.info("bff.purchase.menus sceneType={}", sceneType);
        return menuClient.purchaseMenus(sceneType);
    }

    @GetMapping("/menus/{menuNo}")
    @Operation(summary = "查询购票详情", description = "BFF 通过 menu-service 获取单个购票详情。")
    @RateLimited(resource = "bff-purchase-menu-detail")
    public ApiResponse<PurchaseMenuItemView> menuDetail(@PathVariable String menuNo) {
        log.info("bff.purchase.menu-detail menuNo={}", menuNo);
        return menuClient.purchaseMenu(menuNo);
    }

    @GetMapping("/resources")
    @Operation(summary = "查询购票页资源位", description = "BFF 通过 admin-config-service 获取购票页资源位，底层先查 Redis，未命中再查数据库。")
    @RateLimited(resource = "bff-purchase-resources")
    public ApiResponse<List<CmsResourceSlotView>> resources(
            @RequestParam(defaultValue = DEFAULT_SCENE_TYPE) String sceneType,
            @RequestParam(defaultValue = DEFAULT_PAGE_CODE) String pageCode
    ) {
        log.info("bff.purchase.resources sceneType={} pageCode={}", sceneType, pageCode);
        return adminConfigClient.activeCmsResources(sceneType, pageCode);
    }
}
