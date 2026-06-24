package com.example.hellokitty.order.dto.thirdparty.zhiyoubao;

import java.math.BigDecimal;
import java.util.List;

/**
 * 智游宝下单/发码请求。
 */
public record ZhiyoubaoSendCodeRequest(
        String certificateNo,
        String linkName,
        String linkMobile,
        String orderCode,
        BigDecimal orderPrice,
        String groupNo,
        String payMethod,
        String callbackUrl,
        List<ZhiyoubaoTicketOrder> ticketOrders
) {
}
