package com.example.hellokitty.order.runtime.ticket;

import jakarta.validation.constraints.NotBlank;

/**
 * 票务商品发布状态变更请求。
 */
public record TicketProductStatusUpdateRequest(
        @NotBlank(message = "publishStatus 不能为空")
        String publishStatus,
        String operator,
        String remark
) {
}
