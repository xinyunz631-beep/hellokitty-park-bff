package com.example.hellokitty.pay.provider;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 支付渠道退款结果。
 */
public record ChannelRefundResult(
        String channelRefundNo,
        String refundNo,
        String refundStatus,
        OffsetDateTime refundedAt,
        Map<String, Object> rawPayload,
        boolean mock
) {
}
