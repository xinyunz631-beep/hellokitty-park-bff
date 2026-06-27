package com.example.hellokitty.bff.order;

import com.example.hellokitty.common.order.OrderItemView;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Front-facing order payload without the internal user/openId field.
 */
public record BffOrderView(
        String orderNo,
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
        List<String> appliedCouponNos,
        List<String> lockedCouponNos,
        List<String> releasedCouponNos,
        List<String> refundReturnedCouponNos,
        List<BffOrderCouponView> selectedCoupons,
        List<BffOrderCouponView> appliedCoupons,
        List<BffOrderCouponView> lockedCoupons,
        List<BffOrderCouponView> releasedCoupons,
        List<BffOrderCouponView> refundReturnedCoupons,
        List<BffOrderRejectedCouponView> rejectedCoupons,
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
