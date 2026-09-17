package com.example.hellokitty.adminconfig.dto.ticket;

import jakarta.validation.Valid;

import java.util.List;

/**
 * 票务库存批量更新请求。
 * 批量改价改库存按商品 + startDate/endDate 覆盖整段已生成日历，不使用列表分页。
 * 旧调用仍可只传 items[]。
 */
public record TicketInventoryBatchUpdateRequest(
        String productId,
        String productCode,
        String skuId,
        String startDate,
        String endDate,
        List<Integer> weekdays,
        Long price,
        Integer totalStock,
        Integer safetyStock,
        String publishStatus,
        String saleStatus,
        String restrictionReason,
        @Valid
        List<Item> items,
        String operator
) {

    public TicketInventoryBatchUpdateRequest(List<Item> items, String operator) {
        this(null, null, null, null, null, null, null, null, null, null, null, null, items, operator);
    }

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
