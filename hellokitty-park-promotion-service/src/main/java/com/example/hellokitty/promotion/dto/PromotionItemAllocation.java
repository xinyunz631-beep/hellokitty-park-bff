package com.example.hellokitty.promotion.dto;

import java.util.List;

/**
 * 明细维度优惠分摊结果。
 */
public record PromotionItemAllocation(
        String lineNo,
        String itemId,
        String itemName,
        long originalAmountCent,
        long discountAmountCent,
        long payableAmountCent,
        List<String> discountCodes
) {
}
