package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * 小程序会员券资产视图。
 */
public record PromotionCouponAssetView(
        String couponNo,
        String templateNo,
        String couponName,
        PromotionSceneType sceneType,
        String couponType,
        long thresholdAmountCent,
        long discountAmountCent,
        BigDecimal discountPercent,
        Long maxDiscountCent,
        CouponStatus status,
        String reason,
        OffsetDateTime issuedAt,
        OffsetDateTime validStartAt,
        OffsetDateTime validEndAt,
        OffsetDateTime lockedAt,
        OffsetDateTime usedAt,
        String source,
        String sourceName,
        String packageNo,
        String lockedOrderNo,
        String usedOrderNo,
        String refundReturnStatus,
        String usageThresholdText,
        String applicableScopeText,
        String claimSourceText,
        String usageInstructionHtml
) {
}
