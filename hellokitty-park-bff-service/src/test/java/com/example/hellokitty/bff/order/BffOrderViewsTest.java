package com.example.hellokitty.bff.order;

import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderView;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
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

    @Test
    void orderShouldExposeTopLevelPackageItemsFromPackageDetail() {
        OffsetDateTime time = OffsetDateTime.parse("2026-08-20T17:54:00+08:00");
        Map<String, Object> dining = new java.util.LinkedHashMap<>();
        dining.put("subOrderNo", "TKT20260820175400905S7222N#PKG_ITEM_DINING_1");
        dining.put("pseudoSubOrder", true);
        dining.put("itemNo", "PKG_ITEM_DINING_1");
        dining.put("itemType", "DINING");
        dining.put("itemName", "餐饮家庭套餐");
        dining.put("status", "UNUSED");
        dining.put("unitSettlePriceCent", 39000L);
        dining.put("unitOriginalPriceCent", 46400L);
        dining.put("gift", false);
        dining.put("giftText", "");
        dining.put("trackText", "餐饮家庭套餐，券号 CPN-DINING-1");
        List<Map<String, Object>> packageItems = List.of(dining);
        Map<String, Object> packageDetail = new java.util.LinkedHashMap<>();
        packageDetail.put("pseudoSubOrder", true);
        packageDetail.put("items", packageItems);
        packageDetail.put("packageItems", packageItems);
        OrderView order = new OrderView(
                "TKT20260820175400905S7222N",
                "external-user-1",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "MINI_PROGRAM",
                108800L,
                0L,
                0L,
                0L,
                108800L,
                "quote-1",
                "promotion-1",
                "PAY20260820175401855a231b60b7",
                "paid",
                List.<String>of(),
                "张信云",
                "15366055126",
                null,
                Map.<String, String>of(),
                List.<OrderItemView>of(),
                List.<Map<String, Object>>of(),
                List.<Map<String, Object>>of(),
                time,
                time.plusMinutes(29),
                time.minusMinutes(2),
                time,
                "package",
                null,
                "ACTIVE",
                packageDetail,
                7,
                0
        );

        BffOrderView view = BffOrderViews.order(order);

        assertThat(view.packageItems()).isEqualTo(packageItems);
        assertThat(view.packageDetail().get("packageItems")).isEqualTo(packageItems);
        assertThat(view.packageItemCount()).isEqualTo(7);
        assertThat(view.items()).isEmpty();
    }

    @Test
    void listShouldStripPackageQrImagesAndNotice() {
        Map<String, Object> ticket = new java.util.LinkedHashMap<>();
        ticket.put("itemNo", "PKG_ITEM_TICKET_1");
        ticket.put("itemName", "指定日二日票");
        ticket.put("status", "UNUSED");
        ticket.put("statusText", "待入园");
        ticket.put("unitSettlePriceCent", 40000L);
        ticket.put("gift", false);
        ticket.put("giftText", "");
        ticket.put("codeImage", "data:image/png;base64,AAA");
        ticket.put("qrImage", "data:image/png;base64,BBB");
        ticket.put("ticketVouchers", List.of(Map.of("qrImage", "data:image/png;base64,CCC")));
        ticket.put("qr", Map.of(
                "qrCodePayload", "ZYB-MAIN",
                "qrImage", "data:image/png;base64,DDD"
        ));
        Map<String, Object> packageDetail = new java.util.LinkedHashMap<>();
        packageDetail.put("pseudoSubOrder", true);
        packageDetail.put("productTitle", "家庭套餐");
        packageDetail.put("notice", "<p>很长的须知</p>");
        packageDetail.put("refundRule", "入园后不可部分退");
        packageDetail.put("items", List.of(ticket));
        packageDetail.put("packageItems", List.of(ticket));
        OrderView order = order(
                "TKT20260820175400905S7222N",
                "WAIT_USE",
                Map.of()
        );
        order = new OrderView(
                order.orderNo(),
                order.userId(),
                order.sceneType(),
                order.orderStatus(),
                order.paymentChannel(),
                order.channel(),
                order.originalAmountCent(),
                order.freightAmountCent(),
                order.discountAmountCent(),
                order.freightDiscountCent(),
                order.payableAmountCent(),
                order.quoteSnapshotNo(),
                order.promotionSnapshotNo(),
                order.payNo(),
                order.paymentStatus(),
                order.selectedCouponNos(),
                order.contactName(),
                order.contactPhone(),
                order.remark(),
                order.context(),
                order.items(),
                List.of(Map.of(
                        "codeImage", "data:image/png;base64,EEE",
                        "qrImage", "data:image/png;base64,EEE"
                )),
                order.annualCards(),
                order.paidAt(),
                order.payExpireAt(),
                order.createdAt(),
                order.updatedAt(),
                "package",
                null,
                "ACTIVE",
                packageDetail,
                7,
                0
        );

        BffOrderView view = BffOrderViews.orders(List.of(order)).get(0);

        assertThat(view.ticketVouchers()).isEmpty();
        assertThat(view.packageDetail().get("notice")).isNull();
        assertThat(view.packageDetail().get("refundRule")).isNull();
        assertThat(view.packageDetail().get("productTitle")).isEqualTo("家庭套餐");
        assertThat(view.packageItems()).hasSize(1);
        assertThat(view.packageItems().get(0)).doesNotContainKeys("codeImage", "qrImage", "ticketVouchers");
        assertThat(view.packageItems().get(0).get("statusText")).isEqualTo("待入园");
        assertThat(view.packageItems().get(0).get("unitSettlePriceCent")).isEqualTo(40000L);
        assertThat(view.packageItems().get(0).get("gift")).isEqualTo(false);
        assertThat(view.packageItems().get(0).get("giftText")).isEqualTo("");
        @SuppressWarnings("unchecked")
        Map<String, Object> qr = (Map<String, Object>) view.packageItems().get(0).get("qr");
        assertThat(qr.get("qrCodePayload")).isEqualTo("ZYB-MAIN");
        assertThat(qr).doesNotContainKeys("qrImage", "codeImage");
        assertThat(BffOrderViews.order(order).packageItems().get(0)).doesNotContainKeys("qrImage", "codeImage");
        assertThat(BffOrderViews.order(order).ticketVouchers().get(0).get("codeImage")).isEqualTo("data:image/png;base64,EEE");
        assertThat(BffOrderViews.order(order).ticketVouchers().get(0).get("qrImage")).isNull();
    }

    @Test
    void orderShouldExposeVisitExpiredTicketStatusAsChineseText() {
        OrderView order = order(
                "TKT20260826131928000S7222P",
                "PART_USED",
                Map.of("visitDate", "2026-08-25")
        );

        BffOrderView view = BffOrderViews.order(order);

        assertThat(view.orderStatus()).isEqualTo("已失效");
    }

    @Test
    void orderShouldStayUsableOnTheDayAfterVisitDate() {
        LocalDate visit = LocalDate.now(ZoneId.of("Asia/Shanghai")).minusDays(1);
        OrderView order = order(
                "TKT20260928110000001J2227",
                "WAIT_USE",
                Map.of("visitDate", visit.toString())
        );

        BffOrderView view = BffOrderViews.order(order);

        assertThat(view.orderStatus()).isEqualTo("WAIT_USE");
    }

    @Test
    void orderShouldExpireAfterTheDayFollowingVisitDate() {
        LocalDate visit = LocalDate.now(ZoneId.of("Asia/Shanghai")).minusDays(2);
        OrderView order = order(
                "TKT2026092511580133785222M",
                "WAIT_USE",
                Map.of("visitDate", visit.toString())
        );

        BffOrderView view = BffOrderViews.order(order);

        assertThat(view.orderStatus()).isEqualTo("已失效");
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
