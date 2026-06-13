package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.util.List;

/**
 * 小程序可领取券包视图。当前由 promotion 券模板同源生成，不依赖 admin-config worker。
 */
public record PromotionCouponPackageView(
        String packageNo,
        String packageName,
        PromotionSceneType sceneType,
        List<PromotionCouponTemplateView> coupons,
        boolean claimable,
        String reason
) {
}
