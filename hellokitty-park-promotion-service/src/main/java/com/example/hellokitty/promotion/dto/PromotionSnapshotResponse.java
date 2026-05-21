package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.PromotionSnapshotStatus;

import java.time.OffsetDateTime;

/**
 * 促销快照操作响应。
 */
public record PromotionSnapshotResponse(
        String promotionSnapshotNo,
        String orderNo,
        PromotionSnapshotStatus snapshotStatus,
        OffsetDateTime operatedAt
) {
}
