package com.example.hellokitty.promotion.dto;

import com.example.hellokitty.promotion.domain.PromotionItemType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

/**
 * 促销试算明细行。
 *
 * @param lineNo        前端购物车行号或订单行号
 * @param itemId        票种、SKU 或菜品 ID
 * @param itemType      明细类型
 * @param itemName      明细名称
 * @param categoryId    类目 ID，门票可填票种分组，餐饮可填菜品分类
 * @param brandId       品牌 ID，商城商品使用
 * @param unitPriceCent 单价，单位分
 * @param quantity      数量
 * @param attributes    场景扩展属性，例如 visitDate、touristType、storeId
 */
public record PromotionQuoteItem(
        @NotBlank(message = "明细行号不能为空")
        String lineNo,

        @NotBlank(message = "商品或票项 ID 不能为空")
        String itemId,

        @NotNull(message = "明细类型不能为空")
        PromotionItemType itemType,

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

    /**
     * 计算明细原始金额，单位分。
     */
    public long amountCent() {
        return unitPriceCent * quantity;
    }
}
