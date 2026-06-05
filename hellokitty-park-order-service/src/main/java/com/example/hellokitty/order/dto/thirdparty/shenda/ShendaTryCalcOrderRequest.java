package com.example.hellokitty.order.dto.thirdparty.shenda;

import java.math.BigDecimal;
import java.util.List;

/**
 * 深大订单试算请求。
 */
public record ShendaTryCalcOrderRequest(
        String partyId,
        List<ShendaOrderLine> productLines,
        String productStoreId,
        String storeType,
        String productPromoCodeId,
        BigDecimal useActCoin,
        BigDecimal useCardCoin
) {
}
