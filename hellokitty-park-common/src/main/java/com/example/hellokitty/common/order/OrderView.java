package com.example.hellokitty.common.order;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * 订单展示模型。
 */
public record OrderView(
        String orderNo,
        String userId,
        String sceneType,
        String orderStatus,
        String paymentChannel,
        String channel,
        long originalAmountCent,
        long freightAmountCent,
        long discountAmountCent,
        long freightDiscountCent,
        long payableAmountCent,
        String quoteSnapshotNo,
        String promotionSnapshotNo,
        String payNo,
        String paymentStatus,
        List<String> selectedCouponNos,
        String contactName,
        String contactPhone,
        String remark,
        Map<String, String> context,
        List<OrderItemView> items,
        List<Map<String, Object>> ticketVouchers,
        List<Map<String, Object>> annualCards,
        OffsetDateTime paidAt,
        OffsetDateTime payExpireAt,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
