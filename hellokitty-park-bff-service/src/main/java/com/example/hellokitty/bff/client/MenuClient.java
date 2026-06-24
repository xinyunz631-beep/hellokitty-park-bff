package com.example.hellokitty.bff.client;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.purchase.PurchaseMenuItemView;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * 菜单服务 Feign 客户端。
 */
@FeignClient(name = "hellokitty-park-menu-service", path = "/api/menu")
public interface MenuClient extends ModuleStatusClient {

    /**
     * 查询购票列表。
     */
    @GetMapping("/purchase/list")
    ApiResponse<List<PurchaseMenuItemView>> purchaseMenus(@RequestParam("sceneType") String sceneType);

    /**
     * 查询购票详情。
     */
    @GetMapping("/purchase/{menuNo}")
    ApiResponse<PurchaseMenuItemView> purchaseMenu(@PathVariable("menuNo") String menuNo);
}
