package com.example.hellokitty.order.runtime.hotel;

import java.util.List;

/**
 * 酒店房态批量处理结果。
 */
public record HotelInventoryBatchUpdateResult(
        int affectedDays,
        int affectedItems,
        String batchNo,
        List<String> warnings
) {
}
