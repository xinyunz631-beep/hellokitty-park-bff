package com.example.hellokitty.bff.order;

import java.util.List;

/**
 * 小程序订单物流 BFF 契约。
 */
public final class BffOrderLogisticsRecords {

    private BffOrderLogisticsRecords() {
    }

    public record LogisticsTraceItem(
            String id,
            String timeText,
            String detailText
    ) {
    }

    public record LogisticsData(
            String productImageSrc,
            String statusText,
            String companyText,
            String trackingNumberText,
            String hotlineText,
            String quantityText,
            String totalAmountText,
            String confirmButtonText,
            List<LogisticsTraceItem> traces
    ) {
    }
}
