package com.example.hellokitty.promotion.dto;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 退款退券响应。
 */
public record PromotionCouponRefundReturnResponse(
        String orderNo,
        String refundNo,
        int returnedCount,
        List<String> returnedCouponNos,
        int pendingReviewCount,
        List<String> pendingReviewCouponNos,
        int notReturnedCount,
        List<String> notReturnedCouponNos,
        OffsetDateTime operatedAt
) {
}
