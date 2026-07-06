package com.example.hellokitty.xxljob.shenda;

import java.util.List;

/**
 * 深大商城/酒店库存同步结果。
 */
public record ShendaMallInventorySyncResult(
        String mallMethodName,
        String hotelMethodName,
        int mallFetchedCount,
        int mallMatchedCount,
        int mallUpdatedCount,
        int mallSkippedCount,
        int hotelFetchedCount,
        int hotelMatchedCount,
        int hotelUpdatedCount,
        int hotelSkippedCount,
        List<ShendaMallInventoryChangedItem> mallInsertedItems,
        List<ShendaMallInventoryChangedItem> mallUpdatedItems
) {

    public ShendaMallInventorySyncResult(
            String mallMethodName,
            String hotelMethodName,
            int mallFetchedCount,
            int mallMatchedCount,
            int mallUpdatedCount,
            int mallSkippedCount,
            int hotelFetchedCount,
            int hotelMatchedCount,
            int hotelUpdatedCount,
            int hotelSkippedCount
    ) {
        this(
                mallMethodName,
                hotelMethodName,
                mallFetchedCount,
                mallMatchedCount,
                mallUpdatedCount,
                mallSkippedCount,
                hotelFetchedCount,
                hotelMatchedCount,
                hotelUpdatedCount,
                hotelSkippedCount,
                List.of(),
                List.of()
        );
    }

    public ShendaMallInventorySyncResult {
        mallInsertedItems = mallInsertedItems == null ? List.of() : List.copyOf(mallInsertedItems);
        mallUpdatedItems = mallUpdatedItems == null ? List.of() : List.copyOf(mallUpdatedItems);
    }
}
