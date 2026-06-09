package com.example.hellokitty.adminconfig.dto.hotel;

/**
 * 酒店房态库存单日编辑请求。
 */
public record HotelInventoryDayUpdateRequest(
        Long price,
        Long marketPrice,
        Integer totalStock,
        Integer safetyStock,
        String saleStatus,
        Boolean stopSell,
        Boolean closedToArrival,
        Boolean closedToDeparture,
        Integer minLos,
        Integer maxLos,
        String restrictionReason,
        String operator
) {
}
