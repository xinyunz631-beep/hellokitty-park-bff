package com.example.hellokitty.thirdparty.dto.shenda;

import java.math.BigDecimal;

/**
 * 深大订单试算/下单商品行。
 */
public record ShendaOrderLine(
        String productId,
        Integer quantity,
        BigDecimal unitPrice,
        String rowNo
) {
}
