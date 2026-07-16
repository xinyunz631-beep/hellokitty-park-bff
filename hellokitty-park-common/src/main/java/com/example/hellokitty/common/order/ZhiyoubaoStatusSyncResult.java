package com.example.hellokitty.common.order;

import java.time.LocalDate;
import java.util.List;

/**
 * 智游宝核销状态同步任务执行结果。
 */
public record ZhiyoubaoStatusSyncResult(
        LocalDate startDate,
        LocalDate endDate,
        int candidateCount,
        int successCount,
        int failedCount,
        List<String> syncedOrderNos,
        List<ZhiyoubaoStatusSyncOrder> syncedOrders,
        List<ZhiyoubaoStatusSyncFailure> failures
) {
}
