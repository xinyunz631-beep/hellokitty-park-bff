package com.example.hellokitty.common.api;

import java.util.List;

/**
 * 通用分页响应结构。
 *
 * @param total    总条数
 * @param list     当前页列表
 * @param page     当前页码
 * @param current  兼容前端 ProTable 当前页字段
 * @param pageSize 每页条数
 */
public record PageResult<T>(long total, List<T> list, int page, int current, int pageSize) {

    public PageResult(long total, List<T> list) {
        this(total, list, 1, 1, list == null ? 0 : list.size());
    }

    public PageResult(long total, List<T> list, int page, int pageSize) {
        this(total, list, page, page, pageSize);
    }
}
