package com.example.hellokitty.common.promotion;

/**
 * 订单级未生效券事实。
 */
public record OrderRejectedCouponView(
        String couponNo,
        String reason,
        String unavailableReason,
        String status
) {
}
