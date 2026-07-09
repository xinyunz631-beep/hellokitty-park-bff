package com.example.hellokitty.common.promotion;

/**
 * 订单优惠券展示事实。
 */
public record OrderCouponFactView(
        String couponNo,
        String couponName,
        String displayName
) {
}
