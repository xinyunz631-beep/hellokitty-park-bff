package com.example.hellokitty.bff.order;

/**
 * 订单优惠券前端展示对象，couponNo 用于跳转券详情，displayName 用于页面展示。
 */
public record BffOrderCouponView(
        String couponNo,
        String couponName,
        String displayName
) {
}
