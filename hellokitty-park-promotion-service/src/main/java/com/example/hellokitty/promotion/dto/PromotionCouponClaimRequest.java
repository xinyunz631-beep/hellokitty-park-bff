package com.example.hellokitty.promotion.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 小程序领取优惠券请求。
 */
public record PromotionCouponClaimRequest(
        @NotBlank(message = "用户 ID 不能为空")
        String userId,

        @NotBlank(message = "券模板编号不能为空")
        String templateNo,

        String activityId,

        String activityName,

        String idempotentKey,

        String giftId,

        String giftObjectId,

        String issueBatchId,

        String batchId
) {
    public PromotionCouponClaimRequest(
            String userId,
            String templateNo,
            String activityId,
            String activityName,
            String idempotentKey
    ) {
        this(userId, templateNo, activityId, activityName, idempotentKey, null, null, null, null);
    }
}
