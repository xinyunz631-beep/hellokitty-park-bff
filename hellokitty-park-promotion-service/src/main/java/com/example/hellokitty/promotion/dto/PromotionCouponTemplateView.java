package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.time.OffsetDateTime;

/**
 * 可领取券模板视图。
 */
public record PromotionCouponTemplateView(
        String templateNo,
        String templateName,
        PromotionSceneType sceneType,
        String couponType,
        long thresholdAmountCent,
        long discountAmountCent,
        OffsetDateTime issueStartAt,
        OffsetDateTime issueEndAt,
        OffsetDateTime validStartAt,
        OffsetDateTime validEndAt,
        Integer totalStock,
        int issuedStock,
        Integer remainingStock,
        Integer perUserLimit,
        long claimedCount,
        boolean claimable,
        String reason
) {
}
