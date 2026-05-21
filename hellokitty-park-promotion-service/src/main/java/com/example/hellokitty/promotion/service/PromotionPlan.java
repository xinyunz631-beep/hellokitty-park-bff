package com.example.hellokitty.promotion.service;

import com.example.hellokitty.promotion.dto.PromotionDiscountLine;
import com.example.hellokitty.promotion.dto.PromotionItemAllocation;

import java.util.List;

/**
 * 最优折扣计算后的方案。
 */
record PromotionPlan(
        long originalAmountCent,
        long freightAmountCent,
        long discountAmountCent,
        long freightDiscountCent,
        long payableAmountCent,
        List<PromotionDiscountLine> appliedDiscounts,
        List<PromotionItemAllocation> itemAllocations,
        List<String> mutualExclusionMessages
) {
}
