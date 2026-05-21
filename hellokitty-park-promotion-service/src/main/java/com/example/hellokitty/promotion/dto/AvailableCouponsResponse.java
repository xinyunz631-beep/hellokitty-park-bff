package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.util.List;

/**
 * 可用券查询响应。
 */
public record AvailableCouponsResponse(
        PromotionSceneType sceneType,
        String userId,
        List<PromotionCouponView> coupons
) {
}
