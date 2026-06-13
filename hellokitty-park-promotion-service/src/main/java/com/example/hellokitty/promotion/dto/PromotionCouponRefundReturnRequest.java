package com.example.hellokitty.promotion.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 退款成功后退回已核销优惠券请求。
 */
public record PromotionCouponRefundReturnRequest(
        @NotBlank(message = "用户 ID 不能为空")
        String userId,

        @NotBlank(message = "订单号不能为空")
        String orderNo,

        String refundNo,

        String reason
) {
}
