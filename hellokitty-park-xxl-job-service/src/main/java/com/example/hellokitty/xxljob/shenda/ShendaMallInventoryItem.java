package com.example.hellokitty.xxljob.shenda;

/**
 * 深大商城/酒店库存明细。
 */
public record ShendaMallInventoryItem(
        String inventoryId,
        String spuId,
        String skuId,
        String productCode,
        String barcode,
        String hotelId,
        String roomTypeId,
        String ratePlanId,
        String inventoryDate,
        int stock
) {
}
