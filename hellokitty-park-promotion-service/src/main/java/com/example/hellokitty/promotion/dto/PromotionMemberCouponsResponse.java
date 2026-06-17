package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.util.List;
import java.util.Map;

/**
 * 小程序会员券资产列表响应。
 */
public record PromotionMemberCouponsResponse(
        PromotionSceneType sceneType,
        CouponStatus status,
        List<PromotionCouponAssetView> coupons,
        List<PromotionCouponAssetView> list,
        long total,
        int page,
        int size,
        boolean hasMore,
        Map<CouponStatus, Long> statusCounts
) {
}
