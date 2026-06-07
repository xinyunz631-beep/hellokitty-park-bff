package com.example.hellokitty.common.api;

import java.util.List;

/**
 * 通用分页响应结构。
 *
 * @param total 总条数
 * @param list  当前页列表
 */
public record PageResult<T>(long total, List<T> list) {
}
