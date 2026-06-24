package com.example.hellokitty.pay.dto;

import com.example.hellokitty.pay.domain.PaymentChannel;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 支付退款结果。
 */
public record RefundResponse(
        String payRefundNo,
        String refundNo,
        String orderNo,
        String payNo,
        PaymentChannel channel,
        long amountCent,
        String refundStatus,
        OffsetDateTime refundedAt,
        Map<String, Object> rawPayload
) {
}
