package com.example.hellokitty.adminconfig.dto.ticket;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 门票商品批量排序响应。
 */
@Schema(description = "门票商品批量排序响应")
public record TicketProductSortResponse(
        @Schema(description = "本次更新条数")
        int updatedCount,

        @Schema(description = "归一后的商品 ID 顺序")
        List<String> orderedIds
) {
}
