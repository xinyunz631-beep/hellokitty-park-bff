package com.example.hellokitty.common.order;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 订单详情页轻量轮询快照。
 */
public record OrderStatusSnapshotView(
        String orderNo,
        String sceneType,
        String orderStatus,
        String paymentStatus,
        String fulfillmentStatus,
        String refundStatus,
        String aftersaleStatus,
        String logisticsStatus,
        String reviewStatus,
        String payNo,
        long version,
        OffsetDateTime updatedAt,
        long ticketVoucherVersion,
        List<TicketVoucherSummary> ticketVouchersSummary,
        String orderType,
        String qrDisplayStatus,
        PackageSummary packageSummary
) {
    public OrderStatusSnapshotView(
            String orderNo,
            String sceneType,
            String orderStatus,
            String paymentStatus,
            String fulfillmentStatus,
            String refundStatus,
            String aftersaleStatus,
            String logisticsStatus,
            String reviewStatus,
            String payNo,
            long version,
            OffsetDateTime updatedAt,
            long ticketVoucherVersion,
            List<TicketVoucherSummary> ticketVouchersSummary
    ) {
        this(
                orderNo, sceneType, orderStatus, paymentStatus, fulfillmentStatus, refundStatus, aftersaleStatus,
                logisticsStatus, reviewStatus, payNo, version, updatedAt, ticketVoucherVersion, ticketVouchersSummary,
                null, null, null
        );
    }

    public record PackageSummary(
            boolean allFulfilled,
            int fulfilledCount,
            int itemCount
    ) {
    }

    public record TicketVoucherSummary(
            String ticketCode,
            String voucherCode,
            String ticketStatus,
            int usedNum,
            int totalNum
    ) {
    }
}
