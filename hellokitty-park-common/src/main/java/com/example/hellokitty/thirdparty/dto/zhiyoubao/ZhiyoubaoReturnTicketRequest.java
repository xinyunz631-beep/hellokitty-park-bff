package com.example.hellokitty.thirdparty.dto.zhiyoubao;

/**
 * 智游宝部分退票请求。
 */
public record ZhiyoubaoReturnTicketRequest(
        String orderCode,
        Integer returnNum,
        String thirdReturnCode
) {
}
