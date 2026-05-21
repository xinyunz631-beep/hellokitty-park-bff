package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.PromotionSceneType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

/**
 * 促销试算请求。
 *
 * @param sceneType         业务场景：门票、商城、餐饮
 * @param userId            用户 ID 或会员 UUID
 * @param memberLevel       会员等级
 * @param channel           下单渠道，例如 WECHAT、ALIPAY、H5
 * @param items             参与试算的明细
 * @param freightAmountCent 运费或配送费，单位分
 * @param selectedCouponNos 用户指定使用的优惠券号；为空时系统自动推荐最优券
 * @param context           订单级扩展上下文，例如 visitDate、storeId、deliveryType
 */
public record PromotionQuoteRequest(
        @NotNull(message = "促销场景不能为空")
        PromotionSceneType sceneType,

        @NotBlank(message = "用户 ID 不能为空")
        String userId,

        String memberLevel,

        String channel,

        @NotEmpty(message = "促销试算明细不能为空")
        List<@Valid PromotionQuoteItem> items,

        @Min(value = 0, message = "运费或配送费不能小于 0")
        long freightAmountCent,

        List<String> selectedCouponNos,

        Map<String, String> context
) {
}
