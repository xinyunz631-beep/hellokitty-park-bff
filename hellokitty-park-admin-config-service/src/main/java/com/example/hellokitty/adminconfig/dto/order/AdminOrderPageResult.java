package com.example.hellokitty.adminconfig.dto.order;

import java.util.List;

/**
 * 订单查询页分页结果，额外携带同筛选条件的全量汇总。
 */
public record AdminOrderPageResult<T>(
        long total,
        List<T> list,
        int page,
        int current,
        int pageSize,
        AdminOrderListSummary summary
) {
}
