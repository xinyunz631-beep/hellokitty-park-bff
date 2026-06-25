package com.example.hellokitty.promotion.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 小程序兑换优惠券请求。
 */
public record PromotionCouponExchangeRequest(
        @NotBlank(message = "用户 ID 不能为空")
        String userId,

        @NotBlank(message = "兑换码不能为空")
        String exchangeCode
) {
}
