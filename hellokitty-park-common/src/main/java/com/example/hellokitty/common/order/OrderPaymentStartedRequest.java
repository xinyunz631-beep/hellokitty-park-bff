package com.example.hellokitty.common.order;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * 支付服务预下单成功后回写订单支付流水。
 */
public record OrderPaymentStartedRequest(
        @NotBlank(message = "支付流水号不能为空")
        String payNo,

        @NotBlank(message = "支付渠道不能为空")
        String paymentChannel,

        @Min(value = 0, message = "支付金额不能小于 0")
        long amountCent
) {
}
