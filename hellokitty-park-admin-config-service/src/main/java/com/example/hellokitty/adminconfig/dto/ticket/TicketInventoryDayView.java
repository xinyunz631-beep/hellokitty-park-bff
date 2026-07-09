package com.example.hellokitty.adminconfig.dto.ticket;

/**
 * 票务库存和价格日历视图。
 */
public record TicketInventoryDayView(
        String id,
        String productId,
        String skuId,
        String date,
        long price,
        int totalStock,
        int soldStock,
        int lockedStock,
        int availableStock,
        int safetyStock,
        String publishStatus,
        String timeSlot,
        String saleStatus,
        String restrictionReason,
        String operator,
        String updatedAt
) {
}
