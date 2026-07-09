package com.example.hellokitty.order.dto.thirdparty.zhiyoubao;

/**
 * 智游宝部分退票请求。
 */
public record ZhiyoubaoReturnTicketRequest(
        String orderCode,
        Integer returnNum,
        String thirdReturnCode
) {
}
