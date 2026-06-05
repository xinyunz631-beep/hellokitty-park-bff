package com.example.hellokitty.thirdparty.dto.zhiyoubao;

/**
 * 智游宝批量退票明细。
 */
public record ZhiyoubaoReturnTicketItem(
        String orderCode,
        Integer returnNum
) {
}
