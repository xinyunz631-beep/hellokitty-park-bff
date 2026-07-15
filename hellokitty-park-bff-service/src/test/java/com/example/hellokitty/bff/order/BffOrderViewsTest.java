package com.example.hellokitty.bff.order;

import com.example.hellokitty.common.order.OrderView;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class BffOrderViewsTest {

    @Test
    void orderShouldExposePendingRefundApplyAsChineseStatus() {
        OrderView order = order(
                "TKT202607151220093639J222Q",
                "WAIT_USE",
                Map.of("aftersaleStatus", "pendingReview")
        );

        BffOrderView view = BffOrderViews.order(order);

        assertThat(view.orderStatus()).isEqualTo("退款申请中");
    }

    @Test
    void orderShouldPreferRefundedTerminalStatusOverApprovedAftersale() {
        OrderView order = order(
                "TKT202607151220093639J222Q",
                "REFUNDED",
                Map.of("aftersaleStatus", "approved")
        );

        BffOrderView view = BffOrderViews.order(order);

        assertThat(view.orderStatus()).isEqualTo("已退款");
    }

    private OrderView order(String orderNo, String orderStatus, Map<String, String> context) {
        OffsetDateTime time = OffsetDateTime.parse("2026-07-15T12:21:02+08:00");
        return new OrderView(
                orderNo,
                "external-user-1",
                "TICKET",
                orderStatus,
                "WECHAT",
                "MINI_PROGRAM",
                18000L,
                0L,
                0L,
                0L,
                18000L,
                "quote-1",
                "promotion-1",
                "PAY20260715122009ca629d22f534",
                "paid",
                List.of(),
                "张信云",
                "15366055126",
                null,
                context,
                List.of(),
                List.of(),
                List.of(),
                time.minusMinutes(1),
                time.plusMinutes(29),
                time.minusMinutes(2),
                time
        );
    }
}
