package com.example.hellokitty.pay.provider;

import java.util.Map;

/**
 * 支付渠道预支付结果。
 */
public record ChannelPrepayResult(
        String channelTradeNo,
        String channelPrepayId,
        Map<String, Object> paymentParams,
        String rawResponse
) {
}
