package com.example.hellokitty.common.order;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * 订单取消、退款和履约操作结果。
 */
public record OrderOperationResponse(
        String orderNo,
        String operation,
        String status,
        String message,
        Map<String, Object> data,
        OffsetDateTime operatedAt
) {
}
