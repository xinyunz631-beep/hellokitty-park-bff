package com.example.hellokitty.order.dto;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 订单退款成功后通知会员服务扣减成长值和 K 币。
 */
public record OrderRefundSucceededMessage(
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
