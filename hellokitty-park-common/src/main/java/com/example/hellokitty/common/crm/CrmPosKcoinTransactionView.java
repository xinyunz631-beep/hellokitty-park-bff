package com.example.hellokitty.common.crm;

/**
 * POS K 币扣款或退款结果。
 */
public record CrmPosKcoinTransactionView(
        String transactionNo,
        String orderNo,
        String transactionType,
        long amountCent,
        long beforeBalanceCent,
        long afterBalanceCent,
        boolean idempotent
) {
}
