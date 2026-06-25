package com.example.hellokitty.promotion.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 支付成功后核销优惠请求。
 */
public record PromotionConfirmRequest(
        @NotBlank(message = "用户 ID 不能为空")
        String userId,

        @NotBlank(message = "促销快照号不能为空")
        String promotionSnapshotNo,

        @NotBlank(message = "订单号不能为空")
        String orderNo,

        String payNo
) {
}
