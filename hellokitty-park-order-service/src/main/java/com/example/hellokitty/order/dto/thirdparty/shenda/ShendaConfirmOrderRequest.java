package com.example.hellokitty.order.dto.thirdparty.shenda;

import java.math.BigDecimal;
import java.util.List;

/**
 * 深大确认下单请求。
 */
public record ShendaConfirmOrderRequest(
        String partyId,
        List<ShendaOrderLine> productLines,
        String productStoreId,
        String storeType,
        String productPromoCodeId,
        String billNum,
        BigDecimal useActCoin,
        BigDecimal useCardCoin
) {
}
