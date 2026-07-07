package com.example.hellokitty.common.order;

import java.util.List;
import java.util.Map;

/**
 * 小程序订单中心聚合计数。
 */
public record OrderAggregateCountsView(
        long total,
        Map<String, Long> statusCounts,
        Map<String, Long> tabCounts,
        Map<String, Long> sceneCounts,
        List<OrderTabCountView> tabs
) {
}
