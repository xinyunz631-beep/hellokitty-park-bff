package com.example.hellokitty.thirdparty.service.pos;

/**
 * POS productInfo 解析后的商品行。
 */
public record PosMobileProductLine(
        String lineNo,
        String productId,
        int quantity,
        long unitPriceCent,
        String itemType
) {

    public long amountCent() {
        return unitPriceCent * quantity;
    }
}
