package com.example.hellokitty.adminconfig.dto.order;

/**
 * 后台订单敏感信息单字段查看结果。
 */
public record OrderSensitiveInfoRevealView(
        String field,
        String value
) {
}
