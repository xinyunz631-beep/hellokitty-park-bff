package com.example.hellokitty.common.order;

import java.util.List;

/**
 * 智游宝核销状态同步任务执行结果。
 */
public record ZhiyoubaoStatusSyncResult(
        int candidateCount,
        int successCount,
        int failedCount,
        List<String> syncedOrderNos,
        List<ZhiyoubaoStatusSyncFailure> failures
) {
}
