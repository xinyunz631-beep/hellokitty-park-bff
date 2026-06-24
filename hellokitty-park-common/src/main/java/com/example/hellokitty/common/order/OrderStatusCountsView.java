package com.example.hellokitty.common.order;

/**
 * 我的订单轻量状态角标。
 */
public record OrderStatusCountsView(
        int pendingPay,
        int pendingReceive,
        int pendingReview,
        int aftersale
) {
}
