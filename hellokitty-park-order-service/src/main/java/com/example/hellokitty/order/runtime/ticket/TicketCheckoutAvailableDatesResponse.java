package com.example.hellokitty.order.runtime.ticket;

import java.util.List;

/**
 * 结算页已加购票品反查可售日期与金额响应。
 */
public record TicketCheckoutAvailableDatesResponse(
        String today,
        String startDate,
        String endDate,
        List<DayView> days
) {

    public record DayView(
            String date,
            boolean saleable,
            Long totalPriceCent,
            int minAvailableStock,
            String reason,
            List<ItemView> items
    ) {
    }

    public record ItemView(
            String productCode,
            String skuId,
            int quantity,
            Long priceCent,
            int availableStock,
            boolean saleable,
            String reason
    ) {
    }
}
