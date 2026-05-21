package com.example.hellokitty.pay.dto;

import com.example.hellokitty.pay.domain.PaymentChannel;

import java.time.OffsetDateTime;

/**
 * 支付成功后发送给订单服务的 MQ 消息。
 *
 * @param payNo          支付流水号
 * @param orderNo        订单号
 * @param channel        支付渠道
 * @param channelTradeNo 渠道交易号
 * @param amountCent     支付金额，单位分
 * @param paidAt         支付成功时间
 */
public record PaymentNotifyMessage(
        String payNo,
        String orderNo,
        PaymentChannel channel,
        String channelTradeNo,
        long amountCent,
        OffsetDateTime paidAt
) {
}
