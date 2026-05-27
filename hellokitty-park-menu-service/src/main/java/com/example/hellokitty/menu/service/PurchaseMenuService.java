package com.example.hellokitty.menu.service;

import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.purchase.PurchaseMenuItemView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.menu.repository.PurchaseMenuRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 购票列表业务入口。
 */
@Service
public class PurchaseMenuService {

    private final PurchaseMenuRepository purchaseMenuRepository;

    public PurchaseMenuService(PurchaseMenuRepository purchaseMenuRepository) {
        this.purchaseMenuRepository = purchaseMenuRepository;
    }

    @RateLimited(resource = "menu-service-purchase-list")
    public List<PurchaseMenuItemView> list(String sceneType) {
        return purchaseMenuRepository.findActiveMenus(sceneType);
    }

    @RateLimited(resource = "menu-service-purchase-item")
    public PurchaseMenuItemView detail(String menuNo) {
        return purchaseMenuRepository.findMenu(menuNo)
                .orElseThrow(() -> new BizException("MENU_PURCHASE_ITEM_NOT_FOUND", "购票菜单不存在"));
    }

    @RateLimited(resource = "menu-service-status")
    public ModuleStatus status() {
        return new ModuleStatus("hellokitty-park-menu-service", "UP");
    }
}
