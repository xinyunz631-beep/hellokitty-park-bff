package com.example.hellokitty.common.order;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

import java.util.Map;

/**
 * 小程序提交订单的明细行。
 */
public record OrderSubmitItem(
        @NotBlank(message = "明细行号不能为空")
        String lineNo,

        @NotBlank(message = "商品或票项 ID 不能为空")
        String itemId,

        @NotBlank(message = "明细类型不能为空")
        String itemType,

        @NotBlank(message = "商品或票项名称不能为空")
        String itemName,

        String categoryId,

        String brandId,

        @Min(value = 1, message = "单价必须大于 0")
        long unitPriceCent,

        @Min(value = 1, message = "数量必须大于 0")
        int quantity,

        Map<String, String> attributes
) {

    public long amountCent() {
        return unitPriceCent * quantity;
    }
}
