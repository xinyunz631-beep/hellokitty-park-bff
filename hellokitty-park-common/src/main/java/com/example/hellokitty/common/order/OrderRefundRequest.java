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

        String reason,

        /**
         * 部分退所选行与数量；为空时按整单退款（兼容小程序）。
         */
        List<OrderRefundItemRequest> refundItems
) {
    public OrderRefundRequest(Long refundAmountCent, List<String> lineNos, String reason) {
        this(refundAmountCent, lineNos, reason, null);
    }
}
