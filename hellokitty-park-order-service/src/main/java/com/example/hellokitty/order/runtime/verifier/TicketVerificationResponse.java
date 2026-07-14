package com.example.hellokitty.order.runtime.verifier;

/**
 * 快速通票码核销结果和记录响应。
 *
 * <p>{@code status} 保留当次核销操作结果，{@code effectiveStatus} 表示结合票实例、
 * 履约和订单退款终态后的当前展示状态。</p>
 */
public record TicketVerificationResponse(
        String verificationNo,
        String couponCode,
        String couponName,
        String status,
        String operatorName,
        long verifiedAt,
        String message,
        String effectiveStatus
) {
}
