package com.example.hellokitty.common.order;

import java.time.OffsetDateTime;

/**
 * 商城订单会员确认收货请求。
 */
public record OrderConfirmReceiveRequest(
        OffsetDateTime receivedAt,
        String remark
) {
}
