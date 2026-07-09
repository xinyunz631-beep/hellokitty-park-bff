package com.example.hellokitty.common.order;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.Map;

/**
 * 小程序订单确认和下单的用户选择项。
 */
public record OrderSelectionItem(
        @NotBlank(message = "明细行号不能为空")
        String lineNo,

        @NotBlank(message = "商品、票项或酒店 ID 不能为空")
        String itemId,

        String skuId,

        String itemType,

        @Min(value = 1, message = "数量必须大于 0")
        int quantity,

        Map<String, String> attributes
) {
}
