package com.example.hellokitty.xxljob.shenda;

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
        String h5SalesSource,
        int h5SalesFetchedCount,
        int h5SalesMatchedCount,
        int h5SalesUpdatedCount,
        int h5SalesSkippedCount,
        int hotelFetchedCount,
        int hotelMatchedCount,
        int hotelUpdatedCount,
        int hotelSkippedCount
) {
}
