package com.example.hellokitty.common.order;

import java.util.List;

/**
 * 订单域分页响应结构，兼容 list/total/page/current/pageSize 并补充 hasMore。
 */
public record OrderPageResult<T>(
        long total,
        List<T> list,
        int page,
        int current,
        int pageSize,
        boolean hasMore
) {

    public OrderPageResult(long total, List<T> list, int page, int pageSize) {
        this(total, list, page, page, pageSize, (long) Math.max(1, page) * Math.max(1, pageSize) < total);
    }
}
