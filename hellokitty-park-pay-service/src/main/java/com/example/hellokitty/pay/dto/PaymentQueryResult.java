package com.example.hellokitty.pay.dto;

import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentStatus;

import java.time.OffsetDateTime;

/**
 * 支付渠道主动查询结果。
 */
public record PaymentQueryResult(
        PaymentChannel channel,
        String payNo,
        String channelTradeNo,
        long amountCent,
        PaymentStatus status,
        OffsetDateTime paidAt,
        String rawPayload
) {
}
