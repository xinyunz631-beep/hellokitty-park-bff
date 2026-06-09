package com.example.hellokitty.pay.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * 支付退款请求。
 */
public record RefundRequest(
        @NotBlank(message = "订单退款号不能为空")
        String refundNo,

        @NotBlank(message = "订单号不能为空")
        String orderNo,

        @NotBlank(message = "支付流水号不能为空")
        String payNo,

        @Min(value = 1, message = "退款金额必须大于 0")
        long amountCent,

        String reason
) {
}
