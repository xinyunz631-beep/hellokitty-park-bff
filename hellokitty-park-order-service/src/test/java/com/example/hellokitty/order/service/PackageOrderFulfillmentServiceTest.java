package com.example.hellokitty.order.service;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.order.client.OrderPromotionClient;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper.AftersaleApplicationRow;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper.FulfillmentRow;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper.OrderItemRow;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper.OrderRow;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper.PackageFulfillmentRow;
import com.example.hellokitty.order.runtime.ticket.TicketProductView;
import com.example.hellokitty.order.runtime.ticket.TicketRuntimeRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PackageOrderFulfillmentServiceTest {

    private final JsonMapper objectMapper = JsonMapper.builder().build();

    @Test
    void packageDetailShouldExposePseudoSubOrderQrStatusAndProduct() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                mock(OrderPromotionClient.class),
                objectMapper
        );
        OrderRow row = parentOrder();
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProduct());
        when(ticketRuntimeRepository.findProduct("DINING-FAMILY")).thenReturn(null);
        when(lifecycleMapper.findPackageFulfillments(row.orderNo())).thenReturn(List.of(
                fulfillment("DINING", "DINING", "餐饮家庭套餐", "MEMBER_COUPON", "POS", "UNUSED", "CPN-DINING-1", """
                        {"productCode":"DINING-FAMILY","couponNo":"CPN-DINING-1","qrCodePayload":"CPN-DINING-1","qrSource":"COUPON"}
                        """),
                fulfillment("TICKET", "TICKET", "指定日二日票", "ZHIYOUBAO", "ZHIYOUBAO", "UNUSED", null, """
                        {"productCode":"TICKET-2D","qrSource":"PARENT_TICKET","qrCodePayload":"ZYB-MAIN","codeImage":"https://qr.example/main.png","qrImage":"https://qr.example/main.png"}
                        """)
        ));

        Map<String, Object> detail = service.packageDetail(row, false);

        assertThat(detail.get("qrDisplayStatus")).isEqualTo("ACTIVE");
        assertThat(detail.get("pseudoSubOrder")).isEqualTo(true);
        assertThat(detail.get("productTitle")).isEqualTo("家庭套餐");
        assertThat(String.valueOf(detail.get("refundRule"))).contains("入园后不可部分退");
        assertThat(detail.get("notice")).isNotNull();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("items");
        assertThat(detail.get("packageItems")).isSameAs(items);
        assertThat(items).hasSize(2);

        Map<String, Object> dining = items.get(0);
        assertThat(dining.get("pseudoSubOrder")).isEqualTo(true);
        assertThat(dining.get("subOrderNo")).isEqualTo("TKT20260820180000001#DINING");
        assertThat(dining.get("status")).isEqualTo("UNUSED");
        assertThat(dining.get("statusText")).isEqualTo("待使用");
        assertThat(dining.get("qrDisplayStatus")).isEqualTo("ACTIVE");
        assertThat(dining.get("canUse")).isEqualTo(true);
        assertThat(dining.get("canRefund")).isEqualTo(true);
        assertThat(dining.get("canRefundText")).isEqualTo("可退款");
        assertThat(dining.get("lineNo")).isEqualTo("DINING");
        assertThat(dining.get("qrCodePayload")).isEqualTo("CPN-DINING-1");
        assertThat(dining.get("couponNo")).isEqualTo("CPN-DINING-1");
        assertThat(dining.get("trackText")).isEqualTo("餐饮家庭套餐，券号 CPN-DINING-1");
        assertThat(dining.get("itemTypeText")).isEqualTo("餐饮");
        assertThat(dining.get("fulfillmentTypeText")).isEqualTo("会员券 POS 核销");
        assertThat(dining.get("detailKind")).isEqualTo("COUPON");
        assertThat(dining.get("detailPath")).isEqualTo("/api/bff/orders/TKT20260820180000001/package-items/DINING");
        assertThat(dining.get("couponDetailPath")).isEqualTo("/api/bff/member/coupons/CPN-DINING-1");
        @SuppressWarnings("unchecked")
        Map<String, Object> diningQr = (Map<String, Object>) dining.get("qr");
        assertThat(diningQr.get("source")).isEqualTo("COUPON");
        assertThat(diningQr.get("qrCodePayload")).isEqualTo("CPN-DINING-1");
        assertThat(diningQr.get("displayStatus")).isEqualTo("ACTIVE");
        @SuppressWarnings("unchecked")
        Map<String, Object> diningProduct = (Map<String, Object>) dining.get("product");
        assertThat(diningProduct.get("title")).isEqualTo("餐饮家庭套餐");
        assertThat(diningProduct.get("detailKind")).isEqualTo("COUPON");

        Map<String, Object> ticket = items.get(1);
        assertThat(ticket.get("status")).isEqualTo("UNUSED");
        assertThat(ticket.get("statusText")).isEqualTo("待入园");
        assertThat(ticket.get("codeImage")).isEqualTo("https://qr.example/main.png");
        assertThat(ticket.get("qrImage")).isEqualTo("https://qr.example/main.png");
        @SuppressWarnings("unchecked")
        Map<String, Object> ticketQr = (Map<String, Object>) ticket.get("qr");
        assertThat(ticketQr.get("codeImage")).isEqualTo("https://qr.example/main.png");
        assertThat(ticketQr.get("source")).isEqualTo("PARENT_TICKET");

        Map<String, Object> itemDetail = service.itemDetail(row, "DINING");
        assertThat(itemDetail.get("parentOrderNo")).isEqualTo(row.orderNo());
        assertThat(itemDetail.get("couponNo")).isEqualTo("CPN-DINING-1");
        assertThat(itemDetail.get("product")).isNotNull();
    }

    @Test
    void diningItemShouldShowUsedWhenCouponAlreadyUsedButFulfillmentStillUnused() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                mock(OrderPromotionClient.class),
                objectMapper
        );
        OrderRow row = parentOrder();
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProduct());
        when(lifecycleMapper.findPackageFulfillments(row.orderNo())).thenReturn(List.of(
                fulfillment("DINING", "DINING", "餐饮家庭套餐", "MEMBER_COUPON", "POS", "UNUSED", "CPN-DINING-1", """
                        {"productCode":"DINING-FAMILY","couponNo":"CPN-DINING-1","qrCodePayload":"CPN-DINING-1","qrSource":"COUPON"}
                        """)
        ));
        when(lifecycleMapper.findCouponStatuses(List.of("CPN-DINING-1"))).thenReturn(List.of(
                new OrderLifecycleMapper.CouponStatusRow("CPN-DINING-1", "USED")
        ));

        Map<String, Object> itemDetail = service.itemDetail(row, "DINING");

        assertThat(itemDetail.get("status")).isEqualTo("USED");
        assertThat(itemDetail.get("statusText")).isEqualTo("已使用");
        assertThat(itemDetail.get("canUse")).isEqualTo(false);
        assertThat(itemDetail.get("qrDisplayStatus")).isEqualTo("GRAY");
        assertThat(itemDetail.get("usedQuantity")).isEqualTo(1);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> vouchers = (List<Map<String, Object>>) itemDetail.get("ticketVouchers");
        assertThat(vouchers).singleElement().satisfies(voucher -> {
            assertThat(voucher.get("source")).isEqualTo("COUPON");
            assertThat(voucher.get("ticketStatus")).isEqualTo("USED");
            assertThat(voucher.get("usedNum")).isEqualTo(1);
            assertThat(voucher.get("ticketCode")).isEqualTo("CPN-DINING-1");
        });
    }

    @Test
    void coversAllUnusedItemsShouldIgnoreUsedAndAlreadyRefunded() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                mock(TicketRuntimeRepository.class),
                mock(OrderPromotionClient.class),
                objectMapper
        );
        when(lifecycleMapper.findPackageFulfillments("TKT20260820180000001")).thenReturn(List.of(
                fulfillment("DINING", "DINING", "餐饮家庭套餐", "MEMBER_COUPON", "POS", "UNUSED", "CPN-DINING-1", "{}"),
                fulfillment("TICKET", "TICKET", "指定日二日票", "ZHIYOUBAO", "ZHIYOUBAO", "REFUNDED", null, "{}")
        ));

        assertThat(service.coversAllUnusedItems("TKT20260820180000001", List.of("TICKET"))).isFalse();
        assertThat(service.coversAllUnusedItems("TKT20260820180000001", List.of("DINING"))).isTrue();
        assertThat(service.coversAllUnusedItems("TKT20260820180000001", List.of("DINING", "TICKET"))).isTrue();
    }

    @Test
    void packageListDetailShouldOmitQrImagesAndNotice() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                mock(OrderPromotionClient.class),
                objectMapper
        );
        OrderRow row = parentOrder();
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProduct());
        when(lifecycleMapper.findPackageFulfillments(row.orderNo())).thenReturn(List.of(
                fulfillment("DINING", "DINING", "餐饮家庭套餐", "MEMBER_COUPON", "POS", "UNUSED", "CPN-DINING-1", """
                        {"productCode":"DINING-FAMILY","couponNo":"CPN-DINING-1","qrCodePayload":"CPN-DINING-1","qrSource":"COUPON"}
                        """),
                fulfillment("TICKET", "TICKET", "指定日二日票", "ZHIYOUBAO", "ZHIYOUBAO", "UNUSED", null, """
                        {"productCode":"TICKET-2D","qrSource":"PARENT_TICKET","qrCodePayload":"ZYB-MAIN","codeImage":"https://qr.example/main.png","qrImage":"https://qr.example/main.png"}
                        """)
        ));

        Map<String, Object> detail = service.packageDetail(row, true);

        assertThat(detail.get("notice")).isNull();
        assertThat(detail.get("refundRule")).isNull();
        assertThat(detail.get("productTitle")).isEqualTo("家庭套餐");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("packageItems");
        assertThat(items).hasSize(2);
        Map<String, Object> ticket = items.get(1);
        assertThat(ticket.get("statusText")).isEqualTo("待入园");
        assertThat(ticket.get("itemName")).isEqualTo("指定日二日票");
        assertThat(ticket).doesNotContainKeys("codeImage", "qrImage", "product");
        assertThat(ticket.get("ticketVouchers")).isEqualTo(List.of());
        assertThat(ticket.get("tickets")).isEqualTo(List.of());
        @SuppressWarnings("unchecked")
        Map<String, Object> ticketQr = (Map<String, Object>) ticket.get("qr");
        assertThat(ticketQr).doesNotContainKeys("codeImage", "qrImage");
    }

    @Test
    void validatePackageRefundItemsShouldRejectAlreadyRefundingUnlessCompleting() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                mock(TicketRuntimeRepository.class),
                mock(OrderPromotionClient.class),
                objectMapper
        );
        when(lifecycleMapper.findPackageFulfillments("TKT20260820180000001")).thenReturn(List.of(
                fulfillment("DINING", "DINING", "餐饮家庭套餐", "MEMBER_COUPON", "POS", "REFUNDING", "CPN-DINING-1", "{}")
        ));

        assertThatThrownBy(() -> service.validatePackageRefundItems("TKT20260820180000001", Map.of("DINING", 1)))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ORDER_REFUND_ITEM_INVALID");

        Map<String, Integer> completing = service.validatePackageRefundItems(
                "TKT20260820180000001",
                Map.of("DINING", 1),
                true
        );
        assertThat(completing).containsEntry("DINING", 1);
    }

    @Test
    void giftPackageItemShouldStayVisibleButNotRefundable() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                mock(OrderPromotionClient.class),
                objectMapper
        );
        OrderRow row = parentOrder();
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProductWithFastPass());
        when(lifecycleMapper.findPackageFulfillments(row.orderNo())).thenReturn(List.of(
                fulfillment("DINING", "DINING", "餐饮家庭套餐", "MEMBER_COUPON", "POS", "UNUSED", "CPN-DINING-1",
                        "{\"unitSettlePriceCent\":18000}"),
                fulfillment("FAST_PASS", "FAST_PASS", "80元设备速享", "APK", "APK", "UNUSED", null,
                        "{\"unitSettlePriceCent\":4000}")
        ));

        Map<String, Object> detail = service.packageDetail(row, false);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("packageItems");
        Map<String, Object> gift = items.stream()
                .filter(item -> "FAST_PASS".equals(item.get("itemNo")))
                .findFirst()
                .orElseThrow();
        assertThat(gift.get("gift")).isEqualTo(true);
        assertThat(gift.get("giftText")).isEqualTo("赠品");
        assertThat(gift.get("giftLabel")).isEqualTo("赠品");
        assertThat(gift.get("unitSettlePriceCent")).isEqualTo(0L);
        assertThat(gift.get("canRefund")).isEqualTo(false);
        assertThat(gift.get("canRefundText")).isEqualTo("赠送项目不退款");
        assertThat(gift.get("refundableQuantity")).isEqualTo(0);

        assertThatThrownBy(() -> service.validatePackageRefundItems(row.orderNo(), Map.of("FAST_PASS", 1)))
                .isInstanceOf(BizException.class)
                .hasMessageContaining("赠送项目不退款");
        assertThat(service.hasRefundableUnusedItems(row.orderNo())).isTrue();
        assertThat(service.coversAllUnusedItems(row.orderNo(), List.of("DINING"))).isTrue();
        assertThat(service.suggestedRefundAmountCent(row.orderNo(), Map.of("FAST_PASS", 1), 108800L)).isZero();
        assertThat(service.allRefundablePackageItems(row.orderNo(), false))
                .containsOnlyKeys("DINING");
    }

    @Test
    void refundedPackageShouldMarkSubItemsRefundedAndGray() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                mock(OrderPromotionClient.class),
                objectMapper
        );
        OrderRow row = new OrderRow(
                "TKT20260820180000001",
                "user-1",
                "WECHAT",
                "app",
                "user-1",
                "TICKET",
                "REFUNDED",
                "WECHAT",
                "MINI_PROGRAM",
                null,
                108800L,
                0L,
                0L,
                0L,
                108800L,
                null,
                null,
                null,
                "PAY1",
                "REFUNDED",
                "REFUNDED",
                "张三",
                "13800000000",
                null,
                "{}",
                null,
                null,
                null,
                null,
                "package"
        );
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProduct());
        when(lifecycleMapper.findPackageFulfillments(row.orderNo())).thenReturn(List.of(
                fulfillment("DINING", "DINING", "餐饮家庭套餐", "MEMBER_COUPON", "POS", "REFUNDED", "CPN-DINING-1",
                        "{\"productCode\":\"DINING-FAMILY\",\"couponNo\":\"CPN-DINING-1\"}"),
                fulfillment("TICKET", "TICKET", "指定日二日票", "ZHIYOUBAO", "ZHIYOUBAO", "UNUSED", null, "{}")
        ));

        Map<String, Object> detail = service.packageDetail(row, false);
        assertThat(detail.get("qrDisplayStatus")).isEqualTo("GRAY");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("packageItems");
        assertThat(items).allSatisfy(item -> {
            assertThat(item.get("status")).isEqualTo("REFUNDED");
            assertThat(item.get("statusText")).isEqualTo("已退款");
            assertThat(item.get("qrDisplayStatus")).isEqualTo("GRAY");
            assertThat(item.get("canUse")).isEqualTo(false);
            assertThat(item.get("canRefund")).isEqualTo(false);
            assertThat(item.get("canRefundText")).isEqualTo("已退款");
        });
    }

    @Test
    void hasRefundableUnusedItemsShouldIgnoreAlreadyRefundedRows() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                mock(TicketRuntimeRepository.class),
                mock(OrderPromotionClient.class),
                objectMapper
        );
        when(lifecycleMapper.findPackageFulfillments("TKT-PKG-1")).thenReturn(List.of(
                fulfillment("TICKET", "TICKET", "指定日二日票", "ZHIYOUBAO", "ZHIYOUBAO", "REFUNDED", null, "{}"),
                fulfillment("DINING", "DINING", "餐饮家庭套餐", "MEMBER_COUPON", "POS", "UNUSED", "CPN-DINING-1", "{}")
        ));

        assertThat(service.hasRefundableUnusedItems("TKT-PKG-1")).isTrue();
    }

    @Test
    void wholeOrderRefundApplyingShouldMarkAllUnusedSubItemsApplying() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                mock(OrderPromotionClient.class),
                objectMapper
        );
        OrderRow row = parentOrder();
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProduct());
        when(lifecycleMapper.findLatestRefundApplication(row.orderNo())).thenReturn(new AftersaleApplicationRow(
                "AFTERSALE_1",
                "pendingReview",
                "{\"aftersaleStatus\":\"pendingReview\",\"requestedAmount\":108800}",
                null,
                null
        ));
        when(lifecycleMapper.findPackageFulfillments(row.orderNo())).thenReturn(List.of(
                fulfillment("DINING", "DINING", "餐饮家庭套餐", "MEMBER_COUPON", "POS", "UNUSED", "CPN-DINING-1", "{}"),
                fulfillment("TICKET", "TICKET", "指定日二日票", "ZHIYOUBAO", "ZHIYOUBAO", "UNUSED", null, "{}")
        ));

        Map<String, Object> detail = service.packageDetail(row, true);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("packageItems");
        assertThat(items).allSatisfy(item -> {
            assertThat(item.get("status")).isEqualTo("REFUND_APPLYING");
            assertThat(item.get("statusText")).isEqualTo("退款申请中");
            assertThat(item.get("qrDisplayStatus")).isEqualTo("GRAY");
            assertThat(item.get("canUse")).isEqualTo(false);
            assertThat(item.get("canRefund")).isEqualTo(false);
            assertThat(item.get("canRefundText")).isEqualTo("退款申请中");
        });
    }

    @Test
    void partialRefundApplyingShouldNotOverlayUnselectedSubItems() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                mock(OrderPromotionClient.class),
                objectMapper
        );
        OrderRow row = parentOrder();
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProduct());
        when(lifecycleMapper.findLatestRefundApplication(row.orderNo())).thenReturn(new AftersaleApplicationRow(
                "AFTERSALE_1",
                "pendingReview",
                "{\"packageRefundItems\":[{\"itemNo\":\"DINING\",\"quantity\":1}]}",
                null,
                null
        ));
        when(lifecycleMapper.findPackageFulfillments(row.orderNo())).thenReturn(List.of(
                fulfillment("DINING", "DINING", "餐饮家庭套餐", "MEMBER_COUPON", "POS", "REFUNDING", "CPN-DINING-1", "{}"),
                fulfillment("TICKET", "TICKET", "指定日二日票", "ZHIYOUBAO", "ZHIYOUBAO", "UNUSED", null, "{}")
        ));

        Map<String, Object> detail = service.packageDetail(row, true);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("packageItems");
        assertThat(items.get(0).get("status")).isEqualTo("REFUNDING");
        assertThat(items.get(0).get("statusText")).isEqualTo("退款中");
        assertThat(items.get(1).get("status")).isEqualTo("UNUSED");
        assertThat(items.get(1).get("statusText")).isEqualTo("待入园");
    }

    @Test
    void packageTicketItemShouldSurfaceParentTicketFailure() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                mock(OrderPromotionClient.class),
                objectMapper
        );
        OrderRow row = parentOrder();
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProduct());
        when(lifecycleMapper.findPackageFulfillments(row.orderNo())).thenReturn(List.of(
                fulfillment("TICKET", "TICKET", "指定日二日票", "ZHIYOUBAO", "ZHIYOUBAO", "UNUSED", null, "{}")
        ));
        when(lifecycleMapper.findFulfillments(row.orderNo(), "TICKET", null)).thenReturn(List.of(
                new FulfillmentRow(
                        "FF1",
                        row.orderNo(),
                        "LINE-1",
                        "TICKET",
                        "TICKET_CODE",
                        "FAILED",
                        "ZHIYOUBAO",
                        null,
                        null,
                        "{}",
                        "下单失败：商品编码不存在，请联系提供方确认"
                )
        ));

        Map<String, Object> detail = service.packageDetail(row, false);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("packageItems");
        assertThat(items).hasSize(2);
        Map<String, Object> ticket = items.stream()
                .filter(item -> "TICKET".equals(item.get("itemType")))
                .findFirst()
                .orElseThrow();
        assertThat(ticket.get("status")).isEqualTo("FAILED");
        assertThat(String.valueOf(ticket.get("statusText"))).contains("商品编码不存在");
        assertThat(String.valueOf(ticket.get("trackText"))).contains("指定日二日票");
        assertThat(ticket.get("qrDisplayStatus")).isEqualTo("GRAY");
    }

    @Test
    void fulfillAfterPaidShouldDispatchPseudoItemsWithoutRealChildOrders() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                promotionClient,
                objectMapper
        );
        OrderRow row = parentOrder();
        when(lifecycleMapper.findOrderByOrderNo(row.orderNo())).thenReturn(row);
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProduct());
        when(lifecycleMapper.findPackageFulfillments(row.orderNo()))
                .thenReturn(List.of())
                .thenReturn(List.of(fulfillment(
                        "TICKET",
                        "TICKET",
                        "指定日二日票",
                        "ZHIYOUBAO",
                        "ZHIYOUBAO",
                        "UNUSED",
                        null,
                        "{\"productCode\":\"TICKET-2D\"}"
                )));
        when(promotionClient.issuePackageCoupons(anyMap())).thenReturn(ApiResponse.ok(Map.of(
                "couponNos", List.of("CPN-DINING-1")
        )));
        when(lifecycleMapper.findFulfillments(row.orderNo(), "TICKET", null)).thenReturn(List.of(
                new FulfillmentRow(
                        "F-1",
                        row.orderNo(),
                        "LINE-1",
                        "TICKET",
                        "TICKET_VOUCHER",
                        "ISSUED",
                        "ZHIYOUBAO",
                        "ZYB-MAIN",
                        null,
                        "{\"codeImage\":\"https://qr.example/main.png\",\"qrImage\":\"https://qr.example/main.png\"}",
                        null
                )
        ));
        AtomicInteger ticketCalls = new AtomicInteger();

        service.fulfillAfterPaid(row.orderNo(), ignored -> ticketCalls.incrementAndGet());

        assertThat(ticketCalls.get()).isEqualTo(1);
        verify(lifecycleMapper).updateOrderPackageLink(row.orderNo(), null, "package");
        ArgumentCaptor<String> childOrderNo = ArgumentCaptor.forClass(String.class);
        verify(lifecycleMapper).insertPackageFulfillment(
                eq(row.orderNo()),
                childOrderNo.capture(),
                eq("DINING"),
                eq("DINING"),
                eq("餐饮家庭套餐"),
                eq(1),
                eq("MEMBER_COUPON"),
                eq("POS"),
                eq("UNUSED"),
                eq("CPN-DINING-1"),
                any()
        );
        assertThat(childOrderNo.getValue()).isEqualTo(row.orderNo() + "#DINING");
        verify(lifecycleMapper).insertPackageFulfillment(
                eq(row.orderNo()),
                eq(row.orderNo() + "#TICKET"),
                eq("TICKET"),
                eq("TICKET"),
                eq("指定日二日票"),
                eq(1),
                eq("ZHIYOUBAO"),
                eq("ZHIYOUBAO"),
                eq("UNUSED"),
                isNull(),
                any()
        );
        verify(lifecycleMapper).updatePackageFulfillmentPayload(eq(row.orderNo()), eq("TICKET"), isNull(), any());
    }


    @Test
    void fulfillAfterPaidShouldIssueLocalFastPassQrInsteadOfParentTicket() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                promotionClient,
                objectMapper
        );
        OrderRow row = parentOrder();
        when(lifecycleMapper.findOrderByOrderNo(row.orderNo())).thenReturn(row);
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProductWithFastPass());
        when(lifecycleMapper.findPackageFulfillments(row.orderNo())).thenReturn(List.of());
        when(lifecycleMapper.findFulfillments(row.orderNo(), "TICKET", null)).thenReturn(List.of());
        when(promotionClient.issuePackageCoupons(anyMap())).thenReturn(ApiResponse.ok(Map.of(
                "couponNos", List.of("CPN-DINING-1")
        )));

        service.fulfillAfterPaid(row.orderNo(), ignored -> {});

        ArgumentCaptor<String> payload = ArgumentCaptor.forClass(String.class);
        verify(lifecycleMapper).insertPackageFulfillment(
                eq(row.orderNo()),
                eq(row.orderNo() + "#FAST_PASS"),
                eq("FAST_PASS"),
                eq("FAST_PASS"),
                eq("80元设备速享"),
                eq(3),
                eq("LOCAL_FAST_PASS"),
                eq("APK"),
                eq("UNUSED"),
                isNull(),
                payload.capture()
        );
        assertThat(payload.getValue()).contains("\"qrSource\":\"LOCAL_FAST_PASS\"");
        assertThat(payload.getValue()).contains("qrCodePayload");
        assertThat(payload.getValue()).contains("\"ticketCount\":3");
        assertThat(payload.getValue()).contains("ticketNos");
        verify(lifecycleMapper, times(3)).insertFulfillment(
                any(),
                eq(row.orderNo()),
                startsWith("PKG-FAST_PASS"),
                eq("TICKET"),
                eq("TICKET_CODE"),
                eq("WAIT_USE"),
                eq("LOCAL"),
                any(),
                any(),
                any(),
                isNull()
        );
        ArgumentCaptor<OffsetDateTime> validEndAt = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(lifecycleMapper, times(3)).insertTicketInstance(
                any(),
                eq(row.orderNo()),
                startsWith("PKG-FAST_PASS"),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                eq(LocalDate.parse("2026-08-26")),
                eq(OffsetDateTime.parse("2026-08-26T00:00:00+08:00")),
                validEndAt.capture(),
                eq("unused"),
                any(),
                eq(1),
                eq(1),
                eq(0),
                any(),
                any(),
                any(),
                any(),
                any(),
                any()
        );
        assertThat(validEndAt.getAllValues()).containsOnly(OffsetDateTime.parse("2026-08-27T23:59:59+08:00"));
        verify(lifecycleMapper, never()).updatePackageFulfillmentPayload(eq(row.orderNo()), eq("FAST_PASS"), any(), any());
    }

    @Test
    void packageFastPassShouldNotFailWhenParentTicketFails() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        TicketRuntimeRepository ticketRuntimeRepository = mock(TicketRuntimeRepository.class);
        PackageOrderFulfillmentService service = new PackageOrderFulfillmentService(
                lifecycleMapper,
                ticketRuntimeRepository,
                mock(OrderPromotionClient.class),
                objectMapper
        );
        OrderRow row = parentOrder();
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(packageLine()));
        when(ticketRuntimeRepository.findProduct("PKG-1088")).thenReturn(packageProductWithFastPass());
        when(lifecycleMapper.findPackageFulfillments(row.orderNo())).thenReturn(List.of(
                fulfillment("TICKET", "TICKET", "指定日二日票", "ZHIYOUBAO", "ZHIYOUBAO", "UNUSED", null, "{}"),
                fulfillment("FAST_PASS", "FAST_PASS", "80元设备速享", "LOCAL_FAST_PASS", "APK", "UNUSED", null,
                        "{\"ticketNo\":\"TK-LOCAL-1\",\"qrCodePayload\":\"TK-LOCAL-1\",\"qrSource\":\"LOCAL_FAST_PASS\",\"codeImage\":\"abc\"}")
        ));
        when(lifecycleMapper.findFulfillments(row.orderNo(), "TICKET", null)).thenReturn(List.of(
                new FulfillmentRow(
                        "FF1",
                        row.orderNo(),
                        "LINE-1",
                        "TICKET",
                        "TICKET_CODE",
                        "FAILED",
                        "ZHIYOUBAO",
                        null,
                        null,
                        "{}",
                        "下单失败：商品编码不存在，请联系提供方确认"
                )
        ));

        Map<String, Object> detail = service.packageDetail(row, false);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> items = (List<Map<String, Object>>) detail.get("packageItems");
        Map<String, Object> fastPass = items.stream()
                .filter(item -> "FAST_PASS".equals(item.get("itemType")))
                .findFirst()
                .orElseThrow();
        assertThat(fastPass.get("status")).isEqualTo("UNUSED");
        assertThat(fastPass.get("qrCodePayload")).isEqualTo("TK-LOCAL-1");
        @SuppressWarnings("unchecked")
        Map<String, Object> qr = (Map<String, Object>) fastPass.get("qr");
        assertThat(qr.get("source")).isEqualTo("LOCAL_FAST_PASS");
    }

    private OrderRow parentOrder() {
        return new OrderRow(
                "TKT20260820180000001",
                "user-1",
                "WECHAT",
                "app",
                "user-1",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "MINI_PROGRAM",
                null,
                108800L,
                0L,
                0L,
                0L,
                108800L,
                null,
                null,
                null,
                "PAY1",
                "FULFILLED",
                null,
                "张三",
                "13800000000",
                null,
                "{}",
                null,
                null,
                null,
                null,
                "package"
        );
    }

    private OrderItemRow packageLine() {
        return new OrderItemRow(
                "LINE-1",
                "PKG-1088",
                "TICKET",
                "家庭套餐1088元",
                null,
                null,
                108800L,
                1,
                108800L,
                "{\"productType\":\"package\",\"productCode\":\"PKG-1088\",\"visitDate\":\"2026-08-26\"}"
        );
    }

    private PackageFulfillmentRow fulfillment(
            String itemNo,
            String itemType,
            String itemName,
            String fulfillmentType,
            String verifySource,
            String status,
            String couponNo,
            String payload
    ) {
        return new PackageFulfillmentRow(
                "TKT20260820180000001",
                "TKT20260820180000001#" + itemNo,
                itemNo,
                itemType,
                itemName,
                1,
                0,
                fulfillmentType,
                verifySource,
                status,
                couponNo,
                payload
        );
    }

    private TicketProductView packageProduct() {
        List<TicketProductView.PackageItem> items = List.of(
                new TicketProductView.PackageItem(
                        "DINING",
                        "DINING",
                        "餐饮",
                        "餐饮家庭套餐",
                        1,
                        0L,
                        0L,
                        null,
                        "城堡餐厅",
                        null,
                        List.of(),
                        null,
                        null,
                        null,
                        "MEMBER_COUPON",
                        "会员券 POS 核销",
                        "DINING-FAMILY",
                        "TPL-DINING",
                        null
                ),
                new TicketProductView.PackageItem(
                        "TICKET",
                        "TICKET",
                        "门票",
                        "指定日二日票",
                        1,
                        0L,
                        0L,
                        "2大1小",
                        null,
                        null,
                        List.of(),
                        null,
                        null,
                        null,
                        "ZHIYOUBAO",
                        "智游宝出票",
                        "TICKET-2D",
                        null,
                        null
                )
        );
        return new TicketProductView(
                "1",
                "PKG-1088",
                "家庭套餐1088元",
                null,
                "package",
                "package",
                "套餐",
                null,
                null,
                null,
                null,
                false,
                List.of(),
                null,
                List.of(),
                List.of(),
                null,
                Map.of(),
                List.of(),
                List.of(),
                null,
                108800L,
                108800L,
                "daily",
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                null,
                null,
                null,
                null,
                "入园后不可部分退款",
                false,
                null,
                List.of(),
                List.of(),
                List.of(),
                false,
                false,
                false,
                List.of(),
                List.of(),
                List.of(),
                "published",
                List.of("miniProgram"),
                null,
                null,
                "system",
                null,
                items,
                null
        );
    }

    private TicketProductView packageProductWithFastPass() {
        List<TicketProductView.PackageItem> items = List.of(
                new TicketProductView.PackageItem(
                        "DINING",
                        "DINING",
                        "餐饮",
                        "餐饮家庭套餐",
                        1,
                        0L,
                        0L,
                        null,
                        "城堡餐厅",
                        null,
                        List.of(),
                        null,
                        null,
                        null,
                        "MEMBER_COUPON",
                        "会员券 POS 核销",
                        "DINING-FAMILY",
                        "TPL-DINING",
                        null
                ),
                new TicketProductView.PackageItem(
                        "TICKET",
                        "TICKET",
                        "门票",
                        "指定日二日票",
                        1,
                        0L,
                        0L,
                        "2大1小",
                        null,
                        null,
                        List.of(),
                        null,
                        null,
                        null,
                        "ZHIYOUBAO",
                        "智游宝出票",
                        "TICKET-2D",
                        null,
                        null
                ),
                new TicketProductView.PackageItem(
                        "FAST_PASS",
                        "FAST_PASS",
                        "设备速享",
                        "80元设备速享",
                        3,
                        0L,
                        0L,
                        null,
                        null,
                        null,
                        List.of(),
                        null,
                        null,
                        null,
                        "APK",
                        "扫主二维码核销",
                        "FAST-PASS-80",
                        null,
                        true
                )
        );
        return new TicketProductView(
                "1",
                "PKG-1088",
                "家庭套餐1088元",
                null,
                "package",
                "package",
                "套餐",
                null,
                null,
                null,
                null,
                false,
                List.of(),
                null,
                List.of(),
                List.of(),
                null,
                Map.of(),
                List.of(),
                List.of(),
                null,
                108800L,
                108800L,
                "daily",
                null,
                null,
                null,
                null,
                null,
                null,
                List.of(),
                null,
                null,
                null,
                null,
                "入园后不可部分退款",
                false,
                null,
                List.of(),
                List.of(),
                List.of(),
                false,
                false,
                false,
                List.of(),
                List.of(),
                List.of(),
                "published",
                List.of("miniProgram"),
                null,
                null,
                "system",
                null,
                items,
                null
        );
    }
}
