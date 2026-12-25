package com.example.hellokitty.order.runtime.ticket;

import java.util.List;

/**
 * 结算页已加购票品反查可售日期与金额请求。
 */
public record TicketCheckoutAvailableDatesRequest(
        List<Item> items,
        String startDate,
        String endDate
) {

    public List<Item> safeItems() {
        return items == null ? List.of() : items;
    }

    public record Item(
            String productCode,
            String skuId,
            String variantCode,
            Integer quantity
    ) {
        public Item(String productCode, String skuId, Integer quantity) {
            this(productCode, skuId, null, quantity);
        }
    }
}
