package com.example.hellokitty.adminconfig.dto.ticket;

/**
 * 票务商品审核动作请求。
 */
public record TicketProductAuditActionRequest(
        String operator,
        String remark
) {
}
