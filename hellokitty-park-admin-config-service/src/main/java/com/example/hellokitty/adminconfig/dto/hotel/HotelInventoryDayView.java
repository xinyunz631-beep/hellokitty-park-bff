package com.example.hellokitty.adminconfig.dto.hotel;

/**
 * 管理后台酒店房态库存日视图。
 */
public record HotelInventoryDayView(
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
