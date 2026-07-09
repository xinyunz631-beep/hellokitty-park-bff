package com.example.hellokitty.adminconfig.dto.hotel;

import java.util.List;

/**
 * 酒店房态批量处理请求。
 */
public record HotelInventoryBatchUpdateRequest(
        String hotelId,
        List<String> roomTypeIds,
        List<String> ratePlanIds,
        String startDate,
        String endDate,
        List<Integer> weekdays,
        String priceMode,
        Long price,
        String marketPriceMode,
        Long marketPrice,
        String stockMode,
        Integer totalStock,
        String saleStatus,
        Boolean stopSell,
        Boolean closedToArrival,
        Boolean closedToDeparture,
        Integer minLos,
        Integer maxLos,
        String remark,
        String operator
) {
}
