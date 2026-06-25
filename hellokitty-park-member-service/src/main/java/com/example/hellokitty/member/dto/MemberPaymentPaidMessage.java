package com.example.hellokitty.member.dto;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 支付服务支付成功消息。字段保持与 pay-service PaymentNotifyMessage 对齐。
 */
public record MemberPaymentPaidMessage(
        String payNo,
        String orderNo,
        String channel,
        String channelTradeNo,
        long amountCent,
        OffsetDateTime paidAt,
        Map<String, String> rawPayload
) {
}
