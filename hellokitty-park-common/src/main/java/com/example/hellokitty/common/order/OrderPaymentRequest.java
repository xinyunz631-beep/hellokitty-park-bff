package com.example.hellokitty.common.order;

/**
 * 小程序订单发起支付请求。
 */
public record OrderPaymentRequest(
        String paymentChannel,
        String appId
) {
}
