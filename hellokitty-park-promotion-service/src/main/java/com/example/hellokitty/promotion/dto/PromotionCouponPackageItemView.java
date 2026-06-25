package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.CouponStatus;
import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.time.OffsetDateTime;

/**
 * 会员已拥有券包里的真实券实例。
 */
public record PromotionCouponPackageItemView(
        String couponNo,
        String templateNo,
        String couponName,
        PromotionSceneType sceneType,
        String couponType,
        CouponStatus status,
        String reason,
        OffsetDateTime issuedAt,
        OffsetDateTime validStartAt,
        OffsetDateTime validEndAt,
        OffsetDateTime lockedAt,
        OffsetDateTime usedAt,
        String source,
        String sourceName,
        String refundReturnStatus
) {
}
