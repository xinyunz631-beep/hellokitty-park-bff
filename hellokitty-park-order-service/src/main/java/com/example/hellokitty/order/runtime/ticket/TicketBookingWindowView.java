package com.example.hellokitty.order.runtime.ticket;

/**
 * 门票预订页动态售卖窗口视图。
 */
public record TicketBookingWindowView(
        String today,
        String startDate,
        String endDate,
        int availableDays,
        String maxSaleableDate
) {
}
