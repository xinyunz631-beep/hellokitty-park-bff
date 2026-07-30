package com.example.hellokitty.common.order;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * 部分退款所选订单行。
 */
public record OrderRefundItemRequest(
        @NotBlank(message = "退款行号不能为空")
        String lineNo,

        @Min(value = 1, message = "退款数量至少为 1")
        Integer quantity
) {
}
