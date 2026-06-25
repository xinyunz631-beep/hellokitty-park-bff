package com.example.hellokitty.adminconfig.dto.ticket;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * 小程序门票预定页批量库存日历请求。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record TicketCalendarBatchRequest(
        String channel,
        List<String> productCodes,
        String startDate,
        String endDate,
        String visitDate,
        Boolean includeSkuInventory
) {

    public TicketCalendarBatchRequest(
            String channel,
            List<String> productCodes,
            String startDate,
            String endDate,
            String visitDate
    ) {
        this(channel, productCodes, startDate, endDate, visitDate, null);
    }

    public List<String> safeProductCodes() {
        return productCodes == null ? List.of() : productCodes;
    }

    public boolean includeSkuInventoryEnabled() {
        return Boolean.TRUE.equals(includeSkuInventory);
    }
}
