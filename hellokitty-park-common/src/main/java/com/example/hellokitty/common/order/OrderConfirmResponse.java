package com.example.hellokitty.common.order;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * 小程序统一确认单响应。
 */
public record OrderConfirmResponse(
        String sceneType,
        String channel,
        String paymentChannel,
        List<OrderSubmitItem> items,
        long originalAmountCent,
        long freightAmountCent,
        long discountAmountCent,
        long freightDiscountCent,
        long payableAmountCent,
        String quoteSnapshotNo,
        Map<String, Object> promotionQuote,
        Map<String, String> context,
        List<String> warnings,
        OffsetDateTime confirmedAt
) {
}
