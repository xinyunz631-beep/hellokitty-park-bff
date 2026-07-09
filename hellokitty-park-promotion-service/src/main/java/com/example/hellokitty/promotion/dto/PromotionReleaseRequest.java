package com.example.hellokitty.promotion.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 订单取消或支付超时释放优惠请求。
 */
public record PromotionReleaseRequest(
        @NotBlank(message = "用户 ID 不能为空")
        String userId,

        @NotBlank(message = "促销快照号不能为空")
        String promotionSnapshotNo,

        @NotBlank(message = "订单号不能为空")
        String orderNo,

        String reason
) {
}
