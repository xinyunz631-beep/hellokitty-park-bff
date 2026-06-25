package com.example.hellokitty.adminconfig.dto.ticket;

import jakarta.validation.Valid;

import java.util.List;

/**
 * 票务库存批量更新请求。
 */
public record TicketInventoryBatchUpdateRequest(
        @Valid
        List<Item> items,
        String operator
) {

    public List<Item> safeItems() {
        return items == null ? List.of() : items;
    }

    public record Item(
            String id,
            String inventoryNo,
            String productId,
            String productCode,
            String skuId,
            String date,
            String inventoryDate,
            String timeSlot,
            Long price,
            Integer totalStock,
            Integer safetyStock,
            String publishStatus,
            String saleStatus,
            String restrictionReason,
            String operator
    ) {
    }
}
