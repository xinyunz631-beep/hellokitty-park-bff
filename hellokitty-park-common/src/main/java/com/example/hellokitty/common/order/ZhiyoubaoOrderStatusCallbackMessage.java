package com.example.hellokitty.common.order;

import java.util.Map;

/**
 * 智游宝订单状态回调 MQ 消息，由 thirdparty-service 发布、order-service 消费。
 */
public record ZhiyoubaoOrderStatusCallbackMessage(
        String orderCode,
        String subOrderCode,
        String ticketCode,
        String voucherCode,
        String orderStatus,
        String ticketStatus,
        String status,
        Integer usedNum,
        Integer totalNum,
        Integer returnNum,
        ZhiyoubaoCallbackBusinessType callbackType,
        Map<String, String> fields
) {
}
