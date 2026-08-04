package com.example.hellokitty.adminconfig.dto.order;

import java.util.List;

/**
 * 财务对账分页结果，额外携带同筛选条件的收退款汇总。
 */
public record AdminReconciliationPageResult<T>(
        long total,
        List<T> list,
        int page,
        int current,
        int pageSize,
        AdminReconciliationListSummary summary
) {
}
