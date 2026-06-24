package com.example.hellokitty.common.promotion;

import java.util.List;

/**
 * 订单级优惠券事实视图。
 */
public record PromotionOrderCouponFactsView(
        List<String> appliedCouponNos,
        List<String> lockedCouponNos,
        List<String> releasedCouponNos,
        List<String> refundReturnedCouponNos,
        List<OrderRejectedCouponView> rejectedCoupons
) {
}
