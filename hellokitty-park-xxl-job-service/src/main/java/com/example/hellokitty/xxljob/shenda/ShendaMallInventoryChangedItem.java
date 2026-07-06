package com.example.hellokitty.xxljob.shenda;

/**
 * 深大商城库存同步中发生新增或库存变化的商品。
 */
public record ShendaMallInventoryChangedItem(
        String productCode,
        String goodsName,
        int stock
) {
}
