package com.example.hellokitty.order.runtime.ticket;

/**
 * 票务商品审核动作请求。
 */
public record TicketProductAuditActionRequest(
        String operator,
        String remark
) {
}
