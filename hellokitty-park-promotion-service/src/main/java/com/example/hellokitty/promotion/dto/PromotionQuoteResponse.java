package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 促销试算响应。
 */
public record PromotionQuoteResponse(
        PromotionSceneType sceneType,
        String quoteSnapshotNo,
        long originalAmountCent,
        long freightAmountCent,
        long discountAmountCent,
        long freightDiscountCent,
        long payableAmountCent,
        List<PromotionDiscountLine> appliedDiscounts,
        List<PromotionItemAllocation> itemAllocations,
        List<PromotionCouponView> availableCoupons,
        List<String> mutualExclusionMessages,
        OffsetDateTime quotedAt
) {
}
