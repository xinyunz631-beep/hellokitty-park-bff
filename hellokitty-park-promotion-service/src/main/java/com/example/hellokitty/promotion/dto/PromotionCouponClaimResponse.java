package com.example.hellokitty.promotion.dto;

/**
 * 小程序领取优惠券响应。
 */
public record PromotionCouponClaimResponse(
        PromotionCouponAssetView coupon
) {
}
