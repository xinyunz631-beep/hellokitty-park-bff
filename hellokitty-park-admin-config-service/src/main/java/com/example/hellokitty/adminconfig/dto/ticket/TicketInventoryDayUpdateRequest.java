package com.example.hellokitty.adminconfig.dto.ticket;

import jakarta.validation.constraints.NotBlank;

/**
 * 票务单日库存和价格更新请求。
 */
public record TicketInventoryDayUpdateRequest(
        Long price,
        Integer totalStock,
        Integer safetyStock,
        @NotBlank(message = "publishStatus 不能为空")
        String publishStatus,
        @NotBlank(message = "saleStatus 不能为空")
        String saleStatus,
        String restrictionReason,
        String operator
) {
}
