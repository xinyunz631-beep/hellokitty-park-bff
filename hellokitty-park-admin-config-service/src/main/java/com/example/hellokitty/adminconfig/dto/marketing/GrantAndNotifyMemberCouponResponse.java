package com.example.hellokitty.adminconfig.dto.marketing;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 发券和订阅消息的组合结果；消息先异步排队，后续可返回 SENT/FAILED/UNKNOWN。
 */
@Schema(description = "优惠券发放与订阅消息异步发送结果")
public record GrantAndNotifyMemberCouponResponse(
        String idempotencyKey,
        String memberNo,
        String couponTemplateId,
        String couponTaskNo,
        List<String> couponNos,
        String couponStatus,
        String messageStatus,
        String messageId,
        String messageErrorCode,
        String messageErrorMessage
) {
}
