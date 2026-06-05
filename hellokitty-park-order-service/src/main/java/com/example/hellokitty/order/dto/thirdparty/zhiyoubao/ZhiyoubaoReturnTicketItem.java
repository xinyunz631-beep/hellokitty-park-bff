package com.example.hellokitty.order.dto.thirdparty.zhiyoubao;

/**
 * 智游宝批量退票明细。
 */
public record ZhiyoubaoReturnTicketItem(
        String orderCode,
        Integer returnNum
) {
}
