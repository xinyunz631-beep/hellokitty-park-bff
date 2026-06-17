package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.time.OffsetDateTime;

/**
 * 前端展示的优惠券信息。
 */
public record PromotionCouponView(
        String couponNo,
        String templateNo,
        String couponName,
        PromotionSceneType sceneType,
        long thresholdAmountCent,
        long discountAmountCent,
        CouponStatus status,
        boolean selected,
        String reason,
        OffsetDateTime validEndAt,
        boolean available,
        String unavailableReason,
        long discountAmount,
        int priority,
        String mutexGroup
) {
}
