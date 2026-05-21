package com.example.hellokitty.pay.dto;

import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentStatus;

import java.util.Map;

/**
 * 预支付响应。
 *
 * @param payNo         支付流水号
 * @param orderNo       订单号
 * @param channel       支付渠道
 * @param amountCent    支付金额，单位分
 * @param status        支付流水状态
 * @param paymentParams 小程序端拉起支付需要的参数
 */
public record PrepayResponse(
        String payNo,
        String orderNo,
        PaymentChannel channel,
        long amountCent,
        PaymentStatus status,
        Map<String, Object> paymentParams
) {
}
