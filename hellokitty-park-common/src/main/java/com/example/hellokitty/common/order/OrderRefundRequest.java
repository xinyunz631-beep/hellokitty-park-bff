package com.example.hellokitty.common.order;

import jakarta.validation.constraints.Min;

import java.util.List;

/**
 * 小程序退款或售后申请请求。
 */
public record OrderRefundRequest(
        @Min(value = 0, message = "退款金额不能小于 0")
        Long refundAmountCent,

        List<String> lineNos,

        String reason
) {
}
