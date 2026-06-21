package com.example.hellokitty.common.order;

import java.time.OffsetDateTime;

/**
 * 商城订单会员确认收货结果。
 */
public record OrderConfirmReceiveResponse(
        String orderNo,
        String orderStatus,
        String fulfillmentStatus,
        String reviewStatus,
        OffsetDateTime updatedAt
) {
}
