package com.example.hellokitty.xxljob.shenda;

/**
 * 深大商城库存同步结果。
 */
public record ShendaMallInventorySyncResult(
        String methodName,
        int fetchedCount,
        int matchedCount,
        int updatedCount,
        int skippedCount
) {
}
