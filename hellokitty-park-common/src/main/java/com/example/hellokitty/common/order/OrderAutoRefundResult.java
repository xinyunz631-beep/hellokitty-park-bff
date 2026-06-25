package com.example.hellokitty.common.order;

import java.time.LocalDate;
import java.util.List;

/**
 * 自动退款任务执行结果。
 */
public record OrderAutoRefundResult(
        LocalDate targetDate,
        int candidateCount,
        int successCount,
        int failedCount,
        List<String> refundedOrderNos,
        List<OrderAutoRefundFailure> failures
) {
}
