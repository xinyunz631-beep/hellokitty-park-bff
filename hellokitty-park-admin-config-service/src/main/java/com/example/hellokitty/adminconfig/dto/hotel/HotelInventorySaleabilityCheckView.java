package com.example.hellokitty.adminconfig.dto.hotel;

import java.util.List;

/**
 * 酒店可售校验结果。
 */
public record HotelInventorySaleabilityCheckView(
        boolean available,
        String unavailableReason,
        int roomCount,
        int nightCount,
        long totalAmount,
        int minAvailableStock,
        List<HotelInventorySaleabilityNightView> nights
) {
}
