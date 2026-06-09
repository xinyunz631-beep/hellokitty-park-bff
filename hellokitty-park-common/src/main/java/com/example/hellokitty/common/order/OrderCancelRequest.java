package com.example.hellokitty.common.order;

/**
 * 小程序取消订单请求。
 */
public record OrderCancelRequest(
        String reason
) {
}
