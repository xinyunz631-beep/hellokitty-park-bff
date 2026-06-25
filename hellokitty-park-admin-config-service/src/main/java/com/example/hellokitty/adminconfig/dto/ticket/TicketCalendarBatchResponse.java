package com.example.hellokitty.adminconfig.dto.ticket;

import com.fasterxml.jackson.annotation.JsonInclude;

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

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record CalendarDayView(
            String date,
            long minPriceCent,
            int availableStock,
            String saleStatus,
            String restrictionReason,
            List<SkuInventoryView> skuInventories
    ) {
        public CalendarDayView(
                String date,
                long minPriceCent,
                int availableStock,
                String saleStatus,
                String restrictionReason
        ) {
            this(date, minPriceCent, availableStock, saleStatus, restrictionReason, null);
        }
    }

    public record SkuInventoryView(
            String skuId,
            String variantCode,
            long priceCent,
            int totalStock,
            int soldStock,
            int lockedStock,
            int availableStock,
            String publishStatus,
            String saleStatus,
            String restrictionReason,
            String timeSlot
    ) {
    }
}
