package com.example.hellokitty.adminconfig.service;

import com.example.hellokitty.adminconfig.dto.PurchaseMenuUpsertRequest;
import com.example.hellokitty.adminconfig.repository.PurchaseMenuConfigRepository;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.purchase.PurchaseMenuItemView;
import com.example.hellokitty.common.ratelimit.RateLimited;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 控制台购票列表配置业务入口。
 */
@Service
public class PurchaseMenuConfigService {

    private final PurchaseMenuConfigRepository purchaseMenuConfigRepository;

    public PurchaseMenuConfigService(PurchaseMenuConfigRepository purchaseMenuConfigRepository) {
        this.purchaseMenuConfigRepository = purchaseMenuConfigRepository;
    }

    @RateLimited(resource = "admin-config-purchase-menu-list")
    public List<PurchaseMenuItemView> list(String sceneType) {
        return purchaseMenuConfigRepository.findAll(sceneType);
    }

    @RateLimited(resource = "admin-config-purchase-menu-detail")
    public PurchaseMenuItemView detail(String menuNo) {
        return purchaseMenuConfigRepository.findByMenuNo(menuNo)
                .orElseThrow(() -> new BizException("ADMIN_PURCHASE_MENU_NOT_FOUND", "购票列表配置不存在"));
    }

    @RateLimited(resource = "admin-config-purchase-menu-upsert")
    public PurchaseMenuItemView upsert(PurchaseMenuUpsertRequest request) {
        return purchaseMenuConfigRepository.upsert(
                request.menuNo(),
                request.sceneType(),
                request.menuName(),
                request.subtitle(),
                request.imageUrl(),
                request.linkType(),
                request.linkTarget(),
                request.priceCent(),
                request.originalPriceCent(),
                request.badgeText(),
                request.sortOrder(),
                request.status(),
                request.holidayAvailable(),
                request.startAt(),
                request.endAt(),
                request.description(),
                request.updatedBy()
        );
    }

    @RateLimited(resource = "admin-config-purchase-menu-delete")
    public void delete(String menuNo) {
        purchaseMenuConfigRepository.delete(menuNo);
    }
}
