package com.example.hellokitty.common.order;

import java.util.Map;

/**
 * 订单明细展示模型。
 */
public record OrderItemView(
        String lineNo,
        String itemId,
        String itemType,
        String itemName,
        String categoryId,
        String brandId,
        long unitPriceCent,
        int quantity,
        long amountCent,
        Map<String, String> attributes
) {
}
