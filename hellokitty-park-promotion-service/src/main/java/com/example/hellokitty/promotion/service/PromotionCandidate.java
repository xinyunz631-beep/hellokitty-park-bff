package com.example.hellokitty.promotion.service;

import java.util.List;

/**
 * 规则引擎命中的优惠候选，包含自动促销和优惠券。
 */
record PromotionCandidate(
        String discountCode,
        String discountName,
        String discountType,
        long discountAmountCent,
        boolean freightDiscount,
        boolean coupon,
        String couponNo,
        String mutualGroupCode,
        boolean stackable,
        boolean itemOccupy,
        int priority,
        List<String> affectedLineNos
) {
}
