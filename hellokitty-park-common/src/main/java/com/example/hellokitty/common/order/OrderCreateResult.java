package com.example.hellokitty.common.order;

import java.util.Map;

/**
 * 统一下单结果。
 */
public record OrderCreateResult(
        OrderView order,
        OrderConfirmResponse confirmation,
        Map<String, Object> promotionLock
) {
}
