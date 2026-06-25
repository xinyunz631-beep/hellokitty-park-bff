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
        int hotelFetchedCount,
        int hotelMatchedCount,
        int hotelUpdatedCount,
        int hotelSkippedCount
) {
}
