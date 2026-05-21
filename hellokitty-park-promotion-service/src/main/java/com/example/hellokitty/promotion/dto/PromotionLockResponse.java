package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.PromotionSnapshotStatus;

import java.time.OffsetDateTime;

/**
 * 锁定优惠响应。
 */
public record PromotionLockResponse(
        String promotionSnapshotNo,
        String quoteSnapshotNo,
        String orderNo,
        PromotionSnapshotStatus snapshotStatus,
        long discountAmountCent,
        long payableAmountCent,
        OffsetDateTime lockedAt
) {
}
