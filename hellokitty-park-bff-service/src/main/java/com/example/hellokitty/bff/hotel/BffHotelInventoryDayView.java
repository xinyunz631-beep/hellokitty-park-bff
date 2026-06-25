package com.example.hellokitty.bff.hotel;

/**
 * 小程序酒店房态日历视图。
 */
public record BffHotelInventoryDayView(
        String inventoryId,
        String hotelId,
        String hotelName,
        String roomTypeId,
        String roomTypeTitle,
        String ratePlanId,
        String ratePlanTitle,
        String date,
        long price,
        Long marketPrice,
        int totalStock,
        int soldStock,
        int lockedStock,
        int availableStock,
        int safetyStock,
        String saleStatus,
        boolean stopSell,
        boolean closedToArrival,
        boolean closedToDeparture,
        Integer minLos,
        Integer maxLos,
        String restrictionReason,
        String operator,
        String updatedAt
) {
}
