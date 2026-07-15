package com.example.hellokitty.order.dto.thirdparty.zhiyoubao;

import com.example.hellokitty.common.order.ZhiyoubaoCallbackBusinessType;

import java.util.Map;

/**
 * 外交部标准化后的智游宝订单状态回调。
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
