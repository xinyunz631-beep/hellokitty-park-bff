package com.example.hellokitty.common.order;

/**
 * 自动退款失败明细。
 */
public record OrderAutoRefundFailure(
        String orderNo,
        String code,
        String message
) {
}
