package com.example.hellokitty.order.dto.thirdparty.shenda;

/**
 * 深大退货商品行。
 */
public record ShendaReturnLine(
        String productId,
        Integer quantity,
        String rowNo
) {
}
