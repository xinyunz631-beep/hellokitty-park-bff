package com.example.hellokitty.adminconfig.dto.order;

/**
 * 财务对账页按当前筛选条件汇总的收退款金额。
 */
public record AdminReconciliationListSummary(
        long paidAmountCent,
        long refundAmountCent,
        long netAmountCent,
        long paymentEntryCount,
        long refundEntryCount
) {
}
