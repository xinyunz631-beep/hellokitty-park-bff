package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.PromotionSceneType;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 会员已拥有的真实券包实例。
 */
public record PromotionMemberCouponPackageView(
        String packageNo,
        String packageId,
        String packageName,
        String packageStatus,
        PromotionSceneType sceneType,
        String source,
        String sourceName,
        OffsetDateTime claimedAt,
        OffsetDateTime validEndAt,
        int totalCount,
        int availableCount,
        int usedCount,
        int expiredCount,
        List<PromotionCouponPackageItemView> packageItems
) {
}
