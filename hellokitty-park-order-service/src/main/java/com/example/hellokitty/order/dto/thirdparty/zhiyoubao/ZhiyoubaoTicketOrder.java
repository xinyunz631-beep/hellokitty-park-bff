package com.example.hellokitty.order.dto.thirdparty.zhiyoubao;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 智游宝下单子订单。
 */
public record ZhiyoubaoTicketOrder(
        String orderCode,
        BigDecimal price,
        Integer quantity,
        BigDecimal totalPrice,
        LocalDate occurrenceDate,
        String goodsCode,
        String goodsName,
        String remark
) {
}
