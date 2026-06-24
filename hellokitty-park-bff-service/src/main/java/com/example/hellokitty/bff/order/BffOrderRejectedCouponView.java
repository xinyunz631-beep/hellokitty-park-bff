package com.example.hellokitty.bff.order;

/**
 * BFF 订单详情中的未生效券事实。
 */
public record BffOrderRejectedCouponView(
        String couponNo,
        String reason,
        String unavailableReason,
        String status
) {
}
