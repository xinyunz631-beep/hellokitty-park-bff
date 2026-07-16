package com.example.hellokitty.xxljob.inventory;

import java.time.LocalDate;

/**
 * 门票和酒店库存补足结果。
 */
public record InventoryReplenishmentResult(
        LocalDate ticketStartDate,
        LocalDate ticketEndDate,
        LocalDate hotelStartDate,
        LocalDate hotelEndDate,
        int targetStock,
        long hotelPriceCent,
        int ticketUpdatedCount,
        int ticketInsertedCount,
        int hotelRatePlanUpdatedCount,
        int hotelInventoryUpdatedCount,
        int hotelInventoryInsertedCount,
        String batchNo
) {
}
