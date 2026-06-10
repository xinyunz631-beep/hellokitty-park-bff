package com.example.hellokitty.adminconfig.dto.ticket;

import java.util.List;

/**
 * 票务库存批量更新结果。
 */
public record TicketInventoryBatchUpdateResponse(
        int updatedCount,
        int skippedCount,
        List<FailedItem> failedItems
) {

    public record FailedItem(
            int index,
            String id,
            String productId,
            String skuId,
            String date,
            String code,
            String message
    ) {
    }
}
