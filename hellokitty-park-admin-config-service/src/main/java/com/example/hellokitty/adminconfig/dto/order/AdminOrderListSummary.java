package com.example.hellokitty.adminconfig.dto.order;

/**
 * 订单查询页按当前筛选条件汇总的指标。
 */
public record AdminOrderListSummary(
        long orderCount,
        long paidAmountCent,
        long refundingCount,
        long riskCount,
        long fulfilledCount
) {
}
