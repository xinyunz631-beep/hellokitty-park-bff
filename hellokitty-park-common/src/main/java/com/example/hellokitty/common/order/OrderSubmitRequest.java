package com.example.hellokitty.common.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.Map;

/**
 * 小程序提交订单请求。
 */
public record OrderSubmitRequest(
        @NotBlank(message = "订单场景不能为空")
        String sceneType,

        String memberLevel,

        String channel,

        String paymentChannel,

        @NotEmpty(message = "订单明细不能为空")
        List<@Valid OrderSubmitItem> items,

        @Min(value = 0, message = "运费不能小于 0")
        long freightAmountCent,

        List<String> selectedCouponNos,

        Map<String, String> context,

        String contactName,

        String contactPhone,

        String remark,

        Boolean createPayment
) {
}
