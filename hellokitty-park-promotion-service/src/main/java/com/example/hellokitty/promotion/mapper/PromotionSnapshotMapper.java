package com.example.hellokitty.promotion.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.OffsetDateTime;

/**
 * 促销试算、锁定和核销快照持久化。
 */
@Mapper
public interface PromotionSnapshotMapper {

    int insertSnapshot(
            @Param("snapshotNo") String snapshotNo,
            @Param("quoteSnapshotNo") String quoteSnapshotNo,
            @Param("orderNo") String orderNo,
            @Param("userId") String userId,
            @Param("sceneType") String sceneType,
            @Param("snapshotStatus") String snapshotStatus,
            @Param("originalAmountCent") long originalAmountCent,
            @Param("freightAmountCent") long freightAmountCent,
            @Param("discountAmountCent") long discountAmountCent,
            @Param("freightDiscountCent") long freightDiscountCent,
            @Param("payableAmountCent") long payableAmountCent,
            @Param("selectedCouponNos") String selectedCouponNos,
            @Param("appliedDiscounts") String appliedDiscounts,
            @Param("itemAllocations") String itemAllocations,
            @Param("mutualExclusionPayload") String mutualExclusionPayload,
            @Param("requestPayload") String requestPayload,
            @Param("responsePayload") String responsePayload,
            @Param("expiresAt") OffsetDateTime expiresAt,
            @Param("lockedAt") OffsetDateTime lockedAt
    );

    SnapshotRow findBySnapshotNo(@Param("snapshotNo") String snapshotNo);

    SnapshotRow findBySnapshotNoForUpdate(@Param("snapshotNo") String snapshotNo);

    int updateStatus(
            @Param("snapshotNo") String snapshotNo,
            @Param("orderNo") String orderNo,
            @Param("fromStatus") String fromStatus,
            @Param("toStatus") String toStatus,
            @Param("releaseReason") String releaseReason
    );

    record SnapshotRow(
            String snapshotNo,
            String quoteSnapshotNo,
            String orderNo,
            String userId,
            String sceneType,
            String snapshotStatus,
            long originalAmountCent,
            long freightAmountCent,
            long discountAmountCent,
            long freightDiscountCent,
            long payableAmountCent,
            String selectedCouponNos,
            String appliedDiscounts,
            String itemAllocations,
            String mutualExclusionPayload,
            String requestPayload,
            String responsePayload
    ) {
    }
}
