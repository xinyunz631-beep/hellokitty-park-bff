package com.example.hellokitty.pay.dto;

import com.example.hellokitty.pay.domain.PaymentChannel;

import java.time.OffsetDateTime;

/**
 * 支付渠道回调解析后的统一结果。
 */
public record PaymentCallbackResult(
        PaymentChannel channel,
        String payNo,
        String channelTradeNo,
        long amountCent,
        boolean paid,
        OffsetDateTime paidAt,
        String rawPayload
) {
}
