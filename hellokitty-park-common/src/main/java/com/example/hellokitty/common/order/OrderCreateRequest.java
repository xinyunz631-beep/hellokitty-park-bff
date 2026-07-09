package com.example.hellokitty.common.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;
import java.util.Map;

/**
 * BFF 调用 order-service 落单的内部请求。
 */
public record OrderCreateRequest(
        @NotBlank(message = "订单号不能为空")
        String orderNo,

        @NotBlank(message = "用户 ID 不能为空")
        String userId,

        String platform,

        String appId,

        String externalUserId,

        @NotBlank(message = "订单场景不能为空")
        String sceneType,

        String memberLevel,

        String channel,

        String paymentChannel,

        @NotEmpty(message = "订单明细不能为空")
        List<@Valid OrderSubmitItem> items,

        @Min(value = 0, message = "订单原始金额不能小于 0")
        long originalAmountCent,

        @Min(value = 0, message = "运费不能小于 0")
        long freightAmountCent,

        @Min(value = 0, message = "优惠金额不能小于 0")
        long discountAmountCent,

        @Min(value = 0, message = "运费优惠不能小于 0")
        long freightDiscountCent,

        @Min(value = 0, message = "应付金额不能小于 0")
        long payableAmountCent,

        String quoteSnapshotNo,

        String promotionSnapshotNo,

        List<String> selectedCouponNos,

        Map<String, String> context,

        String contactName,

        String contactPhone,

        String remark
) {
}
