package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * 前端展示的优惠券信息。
 */
public record PromotionCouponView(
        String couponNo,
        String templateNo,
        String couponName,
        PromotionSceneType sceneType,
        String couponType,
        long thresholdAmountCent,
        long discountAmountCent,
        BigDecimal discountPercent,
        Long maxDiscountCent,
        String targetScope,
        List<String> targetIds,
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
