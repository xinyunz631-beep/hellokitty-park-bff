package com.example.hellokitty.adminconfig.dto.ticket;

import java.util.List;

/**
 * 小程序门票预定页批量库存日历响应。
 */
public record TicketCalendarBatchResponse(
        String traceId,
        List<ProductCalendarView> calendars
) {

    public record ProductCalendarView(
            String productCode,
            String status,
            String message,
            List<CalendarDayView> days
    ) {
    }

    public record CalendarDayView(
            String date,
            long minPriceCent,
            int availableStock,
            String saleStatus,
            String restrictionReason
    ) {
    }
}
