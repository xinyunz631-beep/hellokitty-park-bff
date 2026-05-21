package com.example.hellokitty.pay.dto;

import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentStatus;

import java.time.OffsetDateTime;

/**
 * 支付状态查询响应。
 */
public record PaymentStatusResponse(
        String payNo,
        String orderNo,
        PaymentChannel channel,
        PaymentStatus status,
        long amountCent,
        String channelTradeNo,
        OffsetDateTime paidAt
) {
}
