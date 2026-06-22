package com.example.hellokitty.adminconfig.dto.hotel;

import java.util.List;

/**
 * 酒店可售校验单晚结果。
 */
public record HotelInventorySaleabilityNightView(
        String date,
        long price,
        int availableStock,
        int totalStock,
        String saleStatus,
        List<String> restrictionTags,
        boolean missingInventory
) {
}
