package com.example.hellokitty.xxljob.shenda;

/**
 * 深大商城库存明细。
 */
public record ShendaMallInventoryItem(
        String inventoryId,
        String spuId,
        String skuId,
        String productCode,
        String barcode,
        int stock
) {
}
