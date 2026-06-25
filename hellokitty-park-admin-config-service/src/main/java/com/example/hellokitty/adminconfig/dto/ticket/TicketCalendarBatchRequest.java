package com.example.hellokitty.adminconfig.dto.ticket;

import java.util.List;

/**
 * 小程序门票预定页批量库存日历请求。
 */
public record TicketCalendarBatchRequest(
        String channel,
        List<String> productCodes,
        String startDate,
        String endDate,
        String visitDate
) {

    public List<String> safeProductCodes() {
        return productCodes == null ? List.of() : productCodes;
    }
}
