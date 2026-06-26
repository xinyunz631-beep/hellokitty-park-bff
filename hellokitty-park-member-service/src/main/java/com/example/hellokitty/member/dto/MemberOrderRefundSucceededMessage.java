package com.example.hellokitty.member.dto;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 订单服务退款成功消息。字段保持与 order-service OrderRefundSucceededMessage 对齐。
 */
public record MemberOrderRefundSucceededMessage(
        String refundNo,
        String orderNo,
        String sceneType,
        long refundAmountCent,
        long orderPayableAmountCent,
        String refundStatus,
        OffsetDateTime refundedAt,
        Map<String, String> rawPayload
) {
}
