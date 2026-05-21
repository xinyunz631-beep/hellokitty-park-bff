package com.example.hellokitty.promotion.dto;

import java.util.List;

/**
 * 已应用优惠明细。
 *
 * @param discountCode       优惠编码，活动号或优惠券号
 * @param discountName       优惠名称
 * @param discountType       优惠类型
 * @param couponNo           优惠券号，自动促销为空
 * @param discountAmountCent 优惠金额，单位分
 * @param affectedLineNos    影响的明细行
 */
public record PromotionDiscountLine(
        String discountCode,
        String discountName,
        String discountType,
        String couponNo,
        long discountAmountCent,
        List<String> affectedLineNos
) {
}
