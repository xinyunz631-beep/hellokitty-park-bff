package com.example.hellokitty.promotion.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 下单前锁定优惠请求。
 */
public record PromotionLockRequest(
        @NotBlank(message = "用户 ID 不能为空")
        String userId,

        @NotBlank(message = "试算快照号不能为空")
        String quoteSnapshotNo,

        @NotBlank(message = "订单号不能为空")
        String orderNo
) {
}
