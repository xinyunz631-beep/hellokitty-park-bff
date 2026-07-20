package com.example.hellokitty.adminconfig.dto.ticket;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 门票商品批量排序请求。
 */
@Schema(description = "门票商品批量排序请求")
public record TicketProductSortRequest(
        @Schema(description = "全部未删除门票商品数据库 ID，按目标展示顺序排列", requiredMode = Schema.RequiredMode.REQUIRED)
        List<String> orderedIds
) {
}
