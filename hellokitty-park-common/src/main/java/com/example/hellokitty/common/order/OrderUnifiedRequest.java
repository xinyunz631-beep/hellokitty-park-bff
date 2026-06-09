package com.example.hellokitty.common.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.Map;

/**
 * 小程序统一确认单和下单请求。
 */
public record OrderUnifiedRequest(
        @NotNull(message = "订单场景不能为空")
        OrderSceneType sceneType,

        String memberLevel,

        String channel,

        String paymentChannel,

        @NotEmpty(message = "订单明细不能为空")
        List<@Valid OrderSelectionItem> items,

        @Min(value = 0, message = "运费不能小于 0")
        long freightAmountCent,

        List<String> selectedCouponNos,

        Map<String, String> context,

        String contactName,

        String contactPhone,

        String remark
) {
}
