package com.example.hellokitty.thirdparty.dto.order;

import com.example.hellokitty.common.order.ZhiyoubaoCallbackBusinessType;

import java.util.Map;

/**
 * 智游宝订单状态回调标准化请求，供 order-service 记录票务订单履约状态。
 */
public record ZhiyoubaoOrderStatusCallbackRequest(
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
