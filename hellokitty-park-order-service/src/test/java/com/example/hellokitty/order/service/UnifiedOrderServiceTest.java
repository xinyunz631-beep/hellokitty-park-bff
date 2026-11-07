package com.example.hellokitty.order.service;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderCancelRequest;
import com.example.hellokitty.common.order.OrderAggregateCountsView;
import com.example.hellokitty.common.order.OrderConfirmReceiveRequest;
import com.example.hellokitty.common.order.OrderConfirmReceiveResponse;
import com.example.hellokitty.common.order.OrderConfirmResponse;
import com.example.hellokitty.common.order.OrderCreateResult;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.order.OrderPageResult;
import com.example.hellokitty.common.order.OrderRefundItemRequest;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.common.order.PosReturnConfirmedMessage;
import com.example.hellokitty.common.order.OrderSceneType;
import com.example.hellokitty.common.order.OrderSelectionItem;
import com.example.hellokitty.common.order.OrderStatusSnapshotView;
import com.example.hellokitty.common.order.OrderUnifiedRequest;
import com.example.hellokitty.common.order.OrderItemView;
import com.example.hellokitty.common.order.OrderView;
import com.example.hellokitty.common.order.PosSaleConfirmedMessage;
import com.example.hellokitty.common.order.ZhiyoubaoCallbackBusinessType;
import com.example.hellokitty.order.dto.OrderPaymentPaidMessage;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaBillUploadRequest;
import com.example.hellokitty.order.dto.thirdparty.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.order.dto.thirdparty.chuanglan.ChuanglanTicketIssueFailedSmsRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoCodeImageItem;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoCodeImagesResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoOrderStatusCallbackRequest;
import com.example.hellokitty.order.client.OrderPayClient;
import com.example.hellokitty.order.client.OrderPromotionClient;
import com.example.hellokitty.order.dto.OrderRefundSucceededMessage;
import com.example.hellokitty.order.mapper.OrderCatalogMapper;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import com.example.hellokitty.order.runtime.ticket.TicketProductView;
import com.example.hellokitty.order.mq.OrderRefundPublisher;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnifiedOrderServiceTest {

    private static final Clock AFTER_DAILY_SALE_CLOCK = Clock.fixed(
            Instant.parse("2026-06-25T08:01:00Z"),
            ZoneId.of("Asia/Shanghai")
    );

    /** 默认测试时钟早于用例中的游玩日，避免「过去游玩日」硬拦误伤存量用例。 */
    private static final Clock DEFAULT_TEST_CLOCK = Clock.fixed(
            Instant.parse("2026-06-01T02:00:00Z"),
            ZoneId.of("Asia/Shanghai")
    );

    @Test
    void detailShouldBackfillOrderItemImageWhenSnapshotMissingImageAttributes() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 22, 15, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = mallOrderRow("REFUNDED", "FULFILLED", "REFUNDED", now);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "SPU-001",
                "SKU",
                "Hello Kitty 花园套房乐园套票",
                "ROOM-001",
                "hotel",
                100L,
                1,
                100L,
                "{\"skuId\":\"SKU-001\",\"skuName\":\"标准\"}"
        );

        when(lifecycleMapper.findOrder("external-user-1", "MAL202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("MAL202606220001")).thenReturn(List.of(item));
        when(catalogMapper.findOrderItemImage("MALL", "SPU-001", "SKU-001", "ROOM-001"))
                .thenReturn("https://image.hellokittypark.cn/order-item.jpg");

        OrderView view = service.detail("external-user-1", "MAL202606220001");

        Map<String, String> attributes = view.items().get(0).attributes();
        assertThat(attributes.get("imageUrl")).isEqualTo("https://image.hellokittypark.cn/order-item.jpg");
        assertThat(attributes.get("imageSrc")).isEqualTo("https://image.hellokittypark.cn/order-item.jpg");
        assertThat(attributes.get("mainImageUrl")).isEqualTo("https://image.hellokittypark.cn/order-item.jpg");
    }

    @Test
    void confirmShouldRejectVisitDateBeforeServerToday() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        Clock clock = Clock.fixed(Instant.parse("2026-07-30T01:53:00Z"), ZoneId.of("Asia/Shanghai"));
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper, promotionClient, clock);
        LocalDate visitDate = LocalDate.parse("2026-07-29");
        when(catalogMapper.findTicketItem("HKP-PKG-SUMMER-FAM-2D", "HKP-PKG-SUMMER-FAM-2D_standard", visitDate))
                .thenReturn(ticketCatalogRowWithProductType(
                        "HKP-PKG-SUMMER-FAM-2D",
                        "HKP-PKG-SUMMER-FAM-2D_standard",
                        "combo",
                        "暑期家庭票(1日升级2日)"
                ));

        OrderUnifiedRequest request = new OrderUnifiedRequest(
                OrderSceneType.TICKET,
                "L1",
                "MINI_PROGRAM",
                "WECHAT",
                List.of(new OrderSelectionItem(
                        "1",
                        "HKP-PKG-SUMMER-FAM-2D",
                        "HKP-PKG-SUMMER-FAM-2D_standard",
                        "TICKET",
                        1,
                        Map.of("visitDate", visitDate.toString())
                )),
                0L,
                List.of(),
                Map.of("visitDate", visitDate.toString()),
                "倪昌云",
                "18961790898",
                ""
        );

        assertThatThrownBy(() -> service.confirm("external-user-1", request))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code(), exception -> ((BizException) exception).getMessage())
                .containsExactly("ORDER_VISIT_DATE_PASSED", "游玩日期不能早于今天，请重新选择游玩日期");
        verify(catalogMapper, never()).findTicketItem(any(), any(), any());
        verify(promotionClient, never()).quote(any());
    }

    @Test
    void confirmShouldRejectMixedComboAndNightTicketPurchase() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper, promotionClient, AFTER_DAILY_SALE_CLOCK);
        LocalDate visitDate = LocalDate.parse("2026-07-27");
        when(catalogMapper.findTicketItem("10822", "10822_standard", visitDate))
                .thenReturn(ticketCatalogRowWithProductType("10822", "10822_standard", "night", "夜公园票"));
        when(catalogMapper.findTicketItem("HKP-PKG-SUMMER-FAM-SAME", "HKP-PKG-SUMMER-FAM-SAME_standard", visitDate))
                .thenReturn(ticketCatalogRowWithProductType(
                        "HKP-PKG-SUMMER-FAM-SAME",
                        "HKP-PKG-SUMMER-FAM-SAME_standard",
                        "combo",
                        "当日暑期家庭票(1日升级2日)"
                ));

        OrderUnifiedRequest request = new OrderUnifiedRequest(
                OrderSceneType.TICKET,
                "L1",
                "MINI_PROGRAM",
                "WECHAT",
                List.of(
                        new OrderSelectionItem(
                                "1",
                                "10822",
                                "10822_standard",
                                "TICKET",
                                1,
                                Map.of("visitDate", visitDate.toString())
                        ),
                        new OrderSelectionItem(
                                "2",
                                "HKP-PKG-SUMMER-FAM-SAME",
                                "HKP-PKG-SUMMER-FAM-SAME_standard",
                                "TICKET",
                                1,
                                Map.of("visitDate", visitDate.toString())
                        )
                ),
                0L,
                List.of(),
                Map.of(),
                "张三",
                "13800000000",
                ""
        );

        assertThatThrownBy(() -> service.confirm("external-user-1", request))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code(), exception -> ((BizException) exception).getMessage())
                .containsExactly(
                        "ORDER_TICKET_MIXED_PURCHASE_TYPES",
                        "套餐、常规两日票、夜游票不可同时下单，请分开提交（当前包含：夜游票、套餐）"
                );
        verify(promotionClient, never()).quote(any());
    }

    @Test
    void confirmShouldAllowSameExclusiveTicketGroupPurchase() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper, promotionClient, AFTER_DAILY_SALE_CLOCK);
        LocalDate visitDate = LocalDate.parse("2026-07-27");
        when(catalogMapper.findTicketItem("10940", "10940_standard", visitDate))
                .thenReturn(ticketCatalogRowWithProductType("10940", "10940_standard", "doubleDay", "成人票（1日升级2日）"));
        when(catalogMapper.findTicketItem("10941", "10941_standard", visitDate))
                .thenReturn(ticketCatalogRowWithProductType("10941", "10941_standard", "doubleDay", "儿童票（1日升级2日）"));
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(Map.of(
                "originalAmountCent", 47000L,
                "freightAmountCent", 0L,
                "discountAmountCent", 0L,
                "freightDiscountCent", 0L,
                "payableAmountCent", 47000L,
                "quoteSnapshotNo", "QS-DOUBLE-DAY"
        )));

        OrderUnifiedRequest request = new OrderUnifiedRequest(
                OrderSceneType.TICKET,
                "L1",
                "MINI_PROGRAM",
                "WECHAT",
                List.of(
                        new OrderSelectionItem(
                                "1",
                                "10940",
                                "10940_standard",
                                "TICKET",
                                1,
                                Map.of("visitDate", visitDate.toString())
                        ),
                        new OrderSelectionItem(
                                "2",
                                "10941",
                                "10941_standard",
                                "TICKET",
                                1,
                                Map.of("visitDate", visitDate.toString())
                        )
                ),
                0L,
                List.of(),
                Map.of(),
                "张三",
                "13800000000",
                ""
        );

        OrderConfirmResponse response = service.confirm("external-user-1", request);
        assertThat(response.items()).hasSize(2);
        assertThat(response.payableAmountCent()).isEqualTo(47000L);
    }

    @Test
    void confirmShouldAllowFutureTicketVisitDateAfterCurrentDailySaleWindow() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper, promotionClient, AFTER_DAILY_SALE_CLOCK);
        when(catalogMapper.findTicketItem("11060", "11060_standard", LocalDate.parse("2026-06-27")))
                .thenReturn(ticketCatalogRow("11060", "11060_standard", "00:00", "16:00"));
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(Map.of(
                "originalAmountCent", 100L,
                "freightAmountCent", 0L,
                "discountAmountCent", 0L,
                "freightDiscountCent", 0L,
                "payableAmountCent", 100L,
                "quoteSnapshotNo", "QUOTE-1"
        )));

        OrderConfirmResponse response = service.confirm("external-user-1", ticketOrderRequest("2026-06-27"));

        assertThat(response.payableAmountCent()).isEqualTo(100L);
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).attributes().get("visitDate")).isEqualTo("2026-06-27");
    }

    @Test
    void confirmShouldRejectTodayTicketVisitDateAfterCurrentDailySaleWindow() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper, promotionClient, AFTER_DAILY_SALE_CLOCK);
        when(catalogMapper.findTicketItem("11060", "11060_standard", LocalDate.parse("2026-06-25")))
                .thenReturn(ticketCatalogRow("11060", "11060_standard", "00:00", "16:00"));

        assertThatThrownBy(() -> service.confirm("external-user-1", ticketOrderRequest("2026-06-25")))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ORDER_TICKET_DAILY_SALE_TIME_CLOSED");
        verify(promotionClient, never()).quote(any());
    }

    @Test
    void createShouldRejectTodayTicketVisitDateBeforePromotionLockAfterCurrentDailySaleWindow() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper, promotionClient, AFTER_DAILY_SALE_CLOCK);
        when(catalogMapper.findTicketItem("11060", "11060_standard", LocalDate.parse("2026-06-25")))
                .thenReturn(ticketCatalogRow("11060", "11060_standard", "00:00", "16:00"));

        assertThatThrownBy(() -> service.create(
                "external-user-1",
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "external-user-1",
                ticketOrderRequest("2026-06-25")
        )).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ORDER_TICKET_DAILY_SALE_TIME_CLOSED");
        verify(promotionClient, never()).quote(any());
        verify(promotionClient, never()).lock(any());
        verify(lifecycleMapper, never()).insertOrder(
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                anyLong(),
                anyLong(),
                anyLong(),
                anyLong(),
                anyLong(),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class)
        );
    }

    @Test
    void createShouldAutoBypassPaymentWhenCouponCoversPayableAmount() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        Clock clock = Clock.fixed(Instant.parse("2026-06-28T06:19:00Z"), ZoneId.of("Asia/Shanghai"));
        UnifiedOrderService service = new UnifiedOrderService(
                catalogMapper,
                lifecycleMapper,
                promotionClient,
                mock(OrderPayClient.class),
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK",
                clock
        );
        AtomicBoolean autoPaid = new AtomicBoolean(false);
        OrderLifecycleMapper.OrderItemRow ticketItem = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "11060",
                "TICKET",
                "乐园门票",
                "ticket",
                "brand",
                1L,
                1,
                1L,
                "{\"visitDate\":\"2026-06-29\",\"productCode\":\"11060\",\"skuId\":\"11060_standard\",\"skuName\":\"标准票\",\"zhiyoubaoGoodsCode\":\"ZTB-GOODS-1\"}"
        );
        OrderUnifiedRequest request = new OrderUnifiedRequest(
                OrderSceneType.TICKET,
                "L1",
                "MINI_PROGRAM",
                "WECHAT",
                List.of(new OrderSelectionItem(
                        "LINE-1",
                        "11060",
                        "11060_standard",
                        "TICKET",
                        1,
                        Map.of("visitDate", "2026-06-29")
                )),
                0L,
                List.of("COUPON-001"),
                Map.of(),
                "张三",
                "13800000000",
                ""
        );

        when(catalogMapper.findTicketItem("11060", "11060_standard", LocalDate.parse("2026-06-29")))
                .thenReturn(new OrderCatalogMapper.CatalogItemRow(
                        "INV-11060-11060_standard",
                        "11060",
                        "11060_standard",
                        "乐园门票",
                        "TICKET",
                        "ticket",
                        "brand",
                        1L,
                        1000,
                        "00:00",
                        "23:59",
                        "{\"productCode\":\"11060\",\"skuId\":\"11060_standard\",\"skuName\":\"标准票\",\"zhiyoubaoGoodsCode\":\"ZTB-GOODS-1\"}"
                ));
        when(promotionClient.quote(any())).thenReturn(ApiResponse.ok(Map.of(
                "originalAmountCent", 1L,
                "freightAmountCent", 0L,
                "discountAmountCent", 1L,
                "freightDiscountCent", 0L,
                "payableAmountCent", 0L,
                "quoteSnapshotNo", "QUOTE-ZERO-PAY"
        )));
        when(promotionClient.lock(any())).thenReturn(ApiResponse.ok(Map.of("promotionSnapshotNo", "PROMO-ZERO-PAY")));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("confirmed", true)));
        when(lifecycleMapper.updatePaymentStarted(
                any(String.class),
                eq("external-user-1"),
                any(String.class),
                eq("WECHAT"),
                eq(0L)
        )).thenReturn(1);
        when(lifecycleMapper.updatePaid(any(String.class), any(String.class), eq("WECHAT"), any(OffsetDateTime.class)))
                .thenAnswer(invocation -> {
                    autoPaid.set(true);
                    return 1;
                });
        when(lifecycleMapper.findOrderForUpdate(any(String.class))).thenAnswer(invocation ->
                zeroPayTicketOrderRow(invocation.getArgument(0), "PAID", "FULFILLING", OffsetDateTime.now(clock))
        );
        when(lifecycleMapper.findOrder(eq("external-user-1"), any(String.class))).thenAnswer(invocation ->
                zeroPayTicketOrderRow(
                        invocation.getArgument(1),
                        autoPaid.get() ? "WAIT_USE" : "PENDING_PAYMENT",
                        autoPaid.get() ? "WAIT_USE" : "NOT_STARTED",
                        autoPaid.get() ? OffsetDateTime.now(clock) : null
                )
        );
        when(lifecycleMapper.findOrderItems(any(String.class))).thenReturn(List.of(ticketItem));
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", "TKT-ZERO-PAY", "subOrderCode", "LINE-1")
        ));

        OrderCreateResult result = service.create(
                "external-user-1",
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "external-user-1",
                request
        );

        ArgumentCaptor<String> orderNoCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> payNoCaptor = ArgumentCaptor.forClass(String.class);
        verify(lifecycleMapper).updatePaymentStarted(
                orderNoCaptor.capture(),
                eq("external-user-1"),
                payNoCaptor.capture(),
                eq("WECHAT"),
                eq(0L)
        );
        assertThat(payNoCaptor.getValue()).startsWith("BYPASSZERO");
        verify(lifecycleMapper).updatePaid(
                eq(orderNoCaptor.getValue()),
                eq(payNoCaptor.getValue()),
                eq("WECHAT"),
                any(OffsetDateTime.class)
        );
        verify(lifecycleMapper).insertStatusEvent(
                eq(orderNoCaptor.getValue()),
                eq("PAYMENT_PAID"),
                eq("PAYING"),
                eq("PAID"),
                eq("SYSTEM"),
                eq("order-service"),
                any(String.class)
        );
        verify(promotionClient).confirm(argThat(payload ->
                "external-user-1".equals(payload.get("userId"))
                        && "PROMO-ZERO-PAY".equals(payload.get("promotionSnapshotNo"))
                        && orderNoCaptor.getValue().equals(payload.get("orderNo"))
                        && payNoCaptor.getValue().equals(payload.get("payNo"))
        ));
        verify(thirdPartyService).sendZhiyoubaoCode(any());
        assertThat(result.order().paymentStatus()).isEqualTo("paid");
        assertThat(result.order().orderStatus()).isEqualTo("WAIT_USE");
    }


    @Test
    void detailShouldFillOrderItemImageAliasesWhenSnapshotHasOneImageField() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 22, 15, 45, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = mallOrderRow("REFUNDED", "FULFILLED", "REFUNDED", now);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "SPU-001",
                "SKU",
                "Hello Kitty 花园套房乐园套票",
                "ROOM-001",
                "hotel",
                100L,
                1,
                100L,
                "{\"skuId\":\"SKU-001\",\"imageUrl\":\"https://image.hellokittypark.cn/snapshot.jpg\"}"
        );

        when(lifecycleMapper.findOrder("external-user-1", "MAL202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("MAL202606220001")).thenReturn(List.of(item));

        OrderView view = service.detail("external-user-1", "MAL202606220001");

        Map<String, String> attributes = view.items().get(0).attributes();
        assertThat(attributes.get("imageUrl")).isEqualTo("https://image.hellokittypark.cn/snapshot.jpg");
        assertThat(attributes.get("imageSrc")).isEqualTo("https://image.hellokittypark.cn/snapshot.jpg");
        assertThat(attributes.get("mainImageUrl")).isEqualTo("https://image.hellokittypark.cn/snapshot.jpg");
        verify(catalogMapper, never()).findOrderItemImage(any(), any(), any(), any());
    }

    @Test
    void detailShouldQueryOrderItemImageWithBlankSkuWhenSnapshotMissingSkuId() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 22, 16, 20, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = hotelOrderRow("REFUNDED", "FULFILLED", "REFUNDED", now);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-HOTEL-001",
                "HOTEL_ROOM",
                "Hello Kitty Park 主题度假酒店 Hello Kitty 花园套房",
                "room_kitty_suite",
                "HKP-HOTEL-001",
                100L,
                1,
                100L,
                "{\"hotelId\":\"HKP-HOTEL-001\",\"roomTypeId\":\"room_kitty_suite\"}"
        );

        when(lifecycleMapper.findOrder("external-user-1", "HTL202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("HTL202606220001")).thenReturn(List.of(item));
        when(catalogMapper.findOrderItemImage("HOTEL", "HKP-HOTEL-001", "", "room_kitty_suite"))
                .thenReturn("https://image.hellokittypark.cn/hotel-room.jpg");

        OrderView view = service.detail("external-user-1", "HTL202606220001");

        assertThat(view.items().get(0).attributes().get("imageSrc"))
                .isEqualTo("https://image.hellokittypark.cn/hotel-room.jpg");
        verify(catalogMapper).findOrderItemImage("HOTEL", "HKP-HOTEL-001", "", "room_kitty_suite");
    }

    @Test
    void detailShouldExposeReadableAftersaleFailureReasonFromThirdPartyState() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 24, 16, 27, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = mallOrderRow("REFUNDED", "FAILED", "REFUNDED", now);

        when(lifecycleMapper.findOrder("external-user-1", "MAL202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("MAL202606220001")).thenReturn(List.of());
        when(lifecycleMapper.findFulfillments("MAL202606220001", null, null)).thenReturn(List.of(
                new OrderLifecycleMapper.FulfillmentRow(
                        "FF20260624162725B0534475",
                        "MAL202606220001",
                        "LINE-1",
                        "TICKET",
                        "ISSUE",
                        "FAILED",
                        "ZHIYOUBAO",
                        "MAL202606220001",
                        null,
                        "{\"description\":\"下单失败：下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票\"}",
                        "下单失败：下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票"
                )
        ));
        when(lifecycleMapper.findLatestRelevantStatusEvent("MAL202606220001")).thenReturn(
                new OrderLifecycleMapper.StatusEventRow(
                        "ZHIYOUBAO_TICKET_ISSUE_FAILED",
                        "{\"error\":\"下单失败：下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票\"}",
                        now
                )
        );

        OrderView view = service.detail("external-user-1", "MAL202606220001");

        assertThat(view.context().get("aftersaleFailureReason"))
                .isEqualTo("下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票");
        assertThat(view.context().get("orderFailureReason"))
                .isEqualTo("下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票");
        assertThat(view.context().get("fulfillmentFailureReason"))
                .isEqualTo("下单失败：票型:六月当日成人票（2026）,游玩日2026-06-24不在可售期内,可提前预定[1]天后的票");
    }

    @Test
    void detailShouldNotExposeZhiyoubaoSuccessDescriptionAsAftersaleFailureReason() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 7, 25, 9, 1, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = mallOrderRow("REFUNDED", "REFUNDED", "REFUNDED", now);

        when(lifecycleMapper.findOrder("external-user-1", "TKT20260723154132445S7222V")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT20260723154132445S7222V")).thenReturn(List.of());
        when(lifecycleMapper.findFulfillments("TKT20260723154132445S7222V", null, null)).thenReturn(List.of(
                new OrderLifecycleMapper.FulfillmentRow(
                        "FF20260723154141665S72225",
                        "TKT20260723154132445S7222V",
                        "1",
                        "TICKET",
                        "TICKET_CODE",
                        "REFUNDED",
                        "ZHIYOUBAO",
                        "TKT20260723154132445S7222V",
                        "TKT20260723154132445S7222V-1",
                        "{\"code\":\"0\",\"fields\":{\"description\":\"成功\",\"ticketStatus\":\"un_check\",\"orderStatus\":\"un_check\"}}",
                        null
                )
        ));
        when(lifecycleMapper.findLatestRelevantStatusEvent("TKT20260723154132445S7222V")).thenReturn(null);
        when(lifecycleMapper.findLatestRefund("TKT20260723154132445S7222V")).thenReturn(null);

        OrderView view = service.detail("external-user-1", "TKT20260723154132445S7222V");

        assertThat(view.context().get("aftersaleFailureReason")).isNull();
        assertThat(view.context().get("orderFailureReason")).isNull();
        assertThat(view.context().get("fulfillmentFailureReason")).isNull();
    }

    @Test
    void detailShouldNotExposeOpsRefundSyncRemarkAsAftersaleFailureReason() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 8, 3, 16, 38, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = mallOrderRow("REFUNDED", "REFUNDED", "REFUNDED", now);

        when(lifecycleMapper.findOrder("external-user-1", "TKT202607262026456399J2224")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202607262026456399J2224")).thenReturn(List.of());
        when(lifecycleMapper.findFulfillments("TKT202607262026456399J2224", null, null)).thenReturn(List.of());
        when(lifecycleMapper.findLatestRelevantStatusEvent("TKT202607262026456399J2224")).thenReturn(
                new OrderLifecycleMapper.StatusEventRow(
                        "PAY_REFUND_STATUS_SYNCED",
                        "{\"reason\":\"微信支付已成功，补齐订单退款终态\",\"refundNo\":\"RFZ9D25D33AB4564BE5A9C9CE36AC08A4DF\"}",
                        now
                )
        );
        when(lifecycleMapper.findLatestRefund("TKT202607262026456399J2224")).thenReturn(null);

        OrderView view = service.detail("external-user-1", "TKT202607262026456399J2224");

        assertThat(view.context().get("aftersaleFailureReason")).isNull();
    }

    @Test
    void detailShouldNotExposeSuccessfulOpsCompensationRefundReasonAsFailure() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 8, 3, 17, 2, 0, 0, ZoneOffset.ofHours(8));
        String orderNo = "TKT202607301017408729J222Q";
        OrderLifecycleMapper.OrderRow row = ticketOrderRow(orderNo, "REFUNDED", "REFUNDED", "REFUNDED", now);

        when(lifecycleMapper.findOrder("external-user-1", orderNo)).thenReturn(row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of());
        when(lifecycleMapper.findFulfillments(orderNo, null, null)).thenReturn(List.of());
        when(lifecycleMapper.findLatestRelevantStatusEvent(orderNo)).thenReturn(null);
        when(lifecycleMapper.findLatestRefund(orderNo)).thenReturn(
                new OrderLifecycleMapper.RefundRow(
                        "RFOPS20260803Q37000A1",
                        "SUCCESS",
                        37000L,
                        "混合单智游宝已退票本地快速通漏退补偿",
                        null,
                        null
                )
        );

        OrderView view = service.detail("external-user-1", orderNo);

        assertThat(view.context().get("aftersaleFailureReason")).isNull();
        assertThat(view.context().get("orderFailureReason")).isNull();
        assertThat(view.context().get("fulfillmentFailureReason")).isNull();
    }

    @Test
    void confirmReceiveShouldCompleteMallOrder() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 22, 2, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = mallOrderRow("FULFILLING", "PROCESSING", "NONE", now.minusMinutes(5));

        when(lifecycleMapper.findOrderForUpdate("MAL202606220001")).thenReturn(row);
        when(lifecycleMapper.updateStatus(
                eq("MAL202606220001"),
                eq(List.of("FULFILLING", "WAIT_USE", "FULFILLED", "USED", "PART_USED")),
                eq("COMPLETED"),
                eq("FULFILLED"),
                eq(null),
                eq(null)
        )).thenReturn(1);

        OrderConfirmReceiveResponse response = service.confirmReceive(
                "external-user-1",
                "MAL202606220001",
                new OrderConfirmReceiveRequest(now, "会员确认收货")
        );

        assertThat(response.orderNo()).isEqualTo("MAL202606220001");
        assertThat(response.orderStatus()).isEqualTo("COMPLETED");
        assertThat(response.fulfillmentStatus()).isEqualTo("FULFILLED");
        assertThat(response.reviewStatus()).isEqualTo("PENDING_REVIEW");
        verify(lifecycleMapper).insertStatusEvent(
                eq("MAL202606220001"),
                eq("CONFIRM_RECEIVE"),
                eq("FULFILLING"),
                eq("COMPLETED"),
                eq("USER"),
                eq("external-user-1"),
                any(String.class)
        );
    }

    @Test
    void statusSnapshotShouldCombineAuxiliaryStatuses() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime orderUpdatedAt = OffsetDateTime.of(2026, 6, 22, 2, 30, 0, 0, ZoneOffset.ofHours(8));
        OffsetDateTime logisticsUpdatedAt = orderUpdatedAt.plusMinutes(1);
        OffsetDateTime aftersaleUpdatedAt = logisticsUpdatedAt.plusMinutes(1);
        OrderLifecycleMapper.OrderRow row = mallOrderRow("FULFILLING", "PROCESSING", "NONE", orderUpdatedAt);

        when(lifecycleMapper.findOrder("external-user-1", "MAL202606220001")).thenReturn(row);
        when(lifecycleMapper.findLatestLogisticsStatus("MAL202606220001"))
                .thenReturn(new OrderLifecycleMapper.AuxiliaryStatusRow("delivering", logisticsUpdatedAt));
        when(lifecycleMapper.findLatestAftersaleStatus("MAL202606220001"))
                .thenReturn(new OrderLifecycleMapper.AuxiliaryStatusRow("processing", aftersaleUpdatedAt));

        OrderStatusSnapshotView snapshot = service.statusSnapshot("external-user-1", "MAL202606220001");

        assertThat(snapshot.orderNo()).isEqualTo("MAL202606220001");
        assertThat(snapshot.orderStatus()).isEqualTo("FULFILLING");
        assertThat(snapshot.paymentStatus()).isEqualTo("paid");
        assertThat(snapshot.fulfillmentStatus()).isEqualTo("PROCESSING");
        assertThat(snapshot.logisticsStatus()).isEqualTo("DELIVERING");
        assertThat(snapshot.aftersaleStatus()).isEqualTo("PROCESSING");
        assertThat(snapshot.reviewStatus()).isEqualTo("NONE");
        assertThat(snapshot.updatedAt()).isEqualTo(aftersaleUpdatedAt);
        assertThat(snapshot.version()).isEqualTo(aftersaleUpdatedAt.toInstant().toEpochMilli());
    }

    @Test
    void confirmReceiveShouldRejectNonMallOrder() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT202606220001",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "WECHAT",
                "L3",
                6800L,
                0L,
                0L,
                0L,
                6800L,
                "quote-1",
                "promotion-1",
                "[]",
                "PAY202606220001",
                "WAIT_USE",
                "NONE",
                "张三",
                "13800000000",
                "",
                "{}",
                OffsetDateTime.of(2026, 6, 22, 2, 30, 0, 0, ZoneOffset.ofHours(8)),
                OffsetDateTime.of(2026, 6, 22, 2, 0, 0, 0, ZoneOffset.ofHours(8)),
                OffsetDateTime.of(2026, 6, 22, 2, 30, 0, 0, ZoneOffset.ofHours(8))
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);

        assertThatThrownBy(() -> service.confirmReceive(
                "external-user-1",
                "TKT202606220001",
                new OrderConfirmReceiveRequest(null, null)
        )).isInstanceOf(BizException.class)
                .hasMessageContaining("当前订单不是商城订单");
    }

    @Test
    void listShouldIgnoreNullSelectedCouponNos() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 22, 3, 10, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "HTL202606220001",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "HOTEL",
                "PENDING_PAYMENT",
                "WECHAT",
                "WECHAT",
                "L3",
                9800L,
                0L,
                0L,
                0L,
                9800L,
                "quote-2",
                "promotion-2",
                "[null,\"CP001\",\" \"]",
                "PAY202606220002",
                "NONE",
                "NONE",
                "李四",
                "13900000000",
                "",
                "{}",
                null,
                updatedAt.minusMinutes(30),
                updatedAt
        );

        when(lifecycleMapper.countUserOrders(eq("external-user-1"), eq("HOTEL"), any(), any())).thenReturn(1L);
        when(lifecycleMapper.findUserOrderNos(eq("external-user-1"), eq("HOTEL"), any(), any(), eq(20), eq(0)))
                .thenReturn(List.of("HTL202606220001"));
        when(lifecycleMapper.findOrder("external-user-1", "HTL202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("HTL202606220001")).thenReturn(List.of());

        assertThat(service.list("external-user-1", "HOTEL", 1, 20).list())
                .singleElement()
                .extracting(order -> order.selectedCouponNos())
                .isEqualTo(List.of("CP001"));
    }

    @Test
    void listShouldRejectTimeRangeOverOneYear() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);

        assertThatThrownBy(() -> service.list(
                "external-user-1",
                "TICKET",
                "2025-06-25 00:00",
                "2026-06-26 00:00",
                1,
                20
        ))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ORDER_TIME_RANGE_TOO_LARGE");
    }

    @Test
    void listForScopeShouldLoadOpenIdAndLegacyImportedOrders() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 3, 18, 20, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow nonMemberOrder = new OrderLifecycleMapper.OrderRow(
                "MAL20260703182000HKP001",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "MALL",
                "FULFILLED",
                "WECHAT",
                "MINI_PROGRAM",
                "",
                6800L,
                0L,
                0L,
                0L,
                6800L,
                "quote-1",
                "promotion-1",
                "[]",
                "PAY20260703182000HKP001",
                "FULFILLED",
                "NONE",
                "张三",
                "13800000000",
                "",
                "{\"memberCheckout\":\"false\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
        OrderLifecycleMapper.OrderRow legacyOrder = legacyImportedOrderRow(updatedAt.minusMinutes(1));

        when(lifecycleMapper.countScopedUserOrders(
                eq("external-user-1"),
                eq("MBR-TEST-001"),
                eq("13800000000"),
                any(),
                eq(true),
                eq("ALL"),
                any(),
                any()
        )).thenReturn(2L);
        when(lifecycleMapper.findScopedUserOrderNos(
                eq("external-user-1"),
                eq("MBR-TEST-001"),
                eq("13800000000"),
                any(),
                eq(true),
                eq("ALL"),
                any(),
                any(),
                eq(20),
                eq(0)
        )).thenReturn(List.of("MAL20260703182000HKP001", "KT157475"));
        when(lifecycleMapper.findOrderByOrderNo("MAL20260703182000HKP001")).thenReturn(nonMemberOrder);
        when(lifecycleMapper.findOrderByOrderNo("KT157475")).thenReturn(legacyOrder);
        when(lifecycleMapper.findOrderItems("MAL20260703182000HKP001")).thenReturn(List.of());
        when(lifecycleMapper.findOrderItems("KT157475")).thenReturn(List.of());

        OrderPageResult<OrderView> result = service.listForScope(
                "external-user-1",
                "MBR-TEST-001",
                "13800000000",
                null,
                true,
                "ALL",
                null,
                null,
                1,
                20
        );

        assertThat(result.total()).isEqualTo(2L);
        assertThat(result.list()).extracting(OrderView::orderNo)
                .containsExactly("MAL20260703182000HKP001", "KT157475");
        assertThat(result.list().get(1).userId()).isEqualTo("LP00435193");
    }

    @Test
    void aggregateCountsForScopeShouldReturnCurrentBffCountsWithoutLoadingOrders() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        when(lifecycleMapper.aggregateScopedOrderCounts(
                eq("external-user-1"),
                eq("MBR-TEST-001"),
                eq("13800000000"),
                any(),
                eq(true),
                eq("ALL"),
                any(),
                any()
        )).thenReturn(List.of(
                new OrderLifecycleMapper.OrderAggregateCountRow("TICKET", "PENDING_PAYMENT", "pendingPay", 1),
                new OrderLifecycleMapper.OrderAggregateCountRow("MALL", "FULFILLING", "pendingReceive", 1),
                new OrderLifecycleMapper.OrderAggregateCountRow("MALL", "COMPLETED", "pendingReview", 1),
                new OrderLifecycleMapper.OrderAggregateCountRow("HOTEL", "CANCELED", "all", 1),
                new OrderLifecycleMapper.OrderAggregateCountRow("HOTEL", "REFUNDING", "aftersale", 1)
        ));

        OrderAggregateCountsView result = service.aggregateCountsForScope(
                "external-user-1",
                "MBR-TEST-001",
                "13800000000",
                null,
                true,
                "ALL",
                "2026-01-01 00:00",
                "2026-07-01 00:00"
        );

        assertThat(result.total()).isEqualTo(5);
        assertThat(result.statusCounts())
                .containsEntry("PENDING_PAYMENT", 1L)
                .containsEntry("FULFILLING", 1L)
                .containsEntry("COMPLETED", 1L)
                .containsEntry("CANCELED", 1L)
                .containsEntry("REFUNDING", 1L);
        assertThat(result.sceneCounts())
                .containsEntry("ALL", 5L)
                .containsEntry("TICKET", 1L)
                .containsEntry("MALL", 2L)
                .containsEntry("HOTEL", 2L);
        assertThat(result.tabs())
                .extracting(tab -> tab.key(), tab -> tab.text(), tab -> tab.count())
                .containsExactly(
                        tuple("all", "全部", 5L),
                        tuple("pendingPay", "待付款", 1L),
                        tuple("pendingReceive", "待使用", 1L),
                        tuple("pendingReview", "待评价", 1L),
                        tuple("aftersale", "退款/售后", 1L)
                );
        verify(lifecycleMapper, never()).findScopedUserOrderNos(any(), any(), any(), any(), any(Boolean.class), any(), any(), any(), anyInt(), anyInt());
        verify(lifecycleMapper, never()).findOrderByOrderNo(any());
    }

    @Test
    void detailForScopeShouldOpenLegacyImportedOrderWithoutOpenIdOwnership() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 3, 18, 25, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow legacyOrder = legacyImportedOrderRow(updatedAt);

        when(lifecycleMapper.findScopedOrder(
                "external-user-1",
                "MBR-TEST-001",
                "13800000000",
                null,
                true,
                "KT157475"
        )).thenReturn(legacyOrder);
        when(lifecycleMapper.findOrderItems("KT157475")).thenReturn(List.of());

        OrderView view = service.detailForScope(
                "external-user-1",
                "MBR-TEST-001",
                "13800000000",
                null,
                true,
                "KT157475"
        );

        assertThat(view.orderNo()).isEqualTo("KT157475");
        assertThat(view.userId()).isEqualTo("LP00435193");
        assertThat(view.context()).containsEntry("legacyImported", "true");
    }

    @Test
    void detailForScopeShouldMarkAnnualCardAsGifteeWhenViewerMatchesHolderMobile() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OrderLifecycleMapper.OrderRow row = giftAnnualCardOrderRow();
        OrderLifecycleMapper.OrderItemRow item = giftAnnualCardOrderItem();
        OrderLifecycleMapper.AnnualCardAssetRow card = giftAnnualCardAssetRowForGiftee();

        when(lifecycleMapper.findScopedOrder("external-user-2", "MBR-TEST-002", "13900001111", null, true, "TKT202606220001"))
                .thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findAnnualCardsByOrder("TKT202606220001")).thenReturn(List.of(card));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of());

        OrderView view = service.detailForScope("external-user-2", "MBR-TEST-002", "13900001111", null, true, "TKT202606220001");

        assertThat(view.items()).singleElement()
                .satisfies(viewItem -> assertThat(viewItem.itemName()).isEqualTo("十周年限定单人年卡（赠送人）"));
        assertThat(view.annualCards()).singleElement()
                .satisfies(annualCard -> {
                    assertThat(annualCard.get("viewerRole")).isEqualTo("GIFTEE");
                    assertThat(annualCard.get("viewerRoleText")).isEqualTo("赠送人");
                });
    }

    @Test
    void detailForScopeShouldMarkAnnualCardAsSelfWhenBuyerAndHolderAreSamePerson() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OrderLifecycleMapper.OrderRow row = giftAnnualCardOrderRow();
        OrderLifecycleMapper.OrderItemRow item = giftAnnualCardOrderItem();
        OrderLifecycleMapper.AnnualCardAssetRow card = giftAnnualCardAssetRow();

        when(lifecycleMapper.findScopedOrder("external-user-1", "MBR-TEST-001", "13800000000", null, true, "TKT202606220001"))
                .thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findAnnualCardsByOrder("TKT202606220001")).thenReturn(List.of(card));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of());

        OrderView view = service.detailForScope("external-user-1", "MBR-TEST-001", "13800000000", null, true, "TKT202606220001");

        assertThat(view.items()).singleElement()
                .satisfies(viewItem -> assertThat(viewItem.itemName()).isEqualTo("十周年限定单人年卡（自用）"));
        assertThat(view.annualCards()).singleElement()
                .satisfies(annualCard -> assertThat(annualCard.get("viewerRole")).isEqualTo("SELF"));
    }

    @Test
    void detailForScopeShouldMarkAnnualCardAsBuyerWhenViewerIsPurchaserOnly() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OrderLifecycleMapper.OrderRow row = giftAnnualCardOrderRow();
        OrderLifecycleMapper.OrderItemRow item = giftAnnualCardOrderItem();
        OrderLifecycleMapper.AnnualCardAssetRow card = new OrderLifecycleMapper.AnnualCardAssetRow(
                "AC202606250001",
                "HKPYP202606250001",
                "TKT202606220001",
                "LINE-1",
                "11060",
                "十周年限定单人年卡",
                "11060_standard",
                "标准票",
                "PENDING_ACTIVATION",
                "李四",
                "13900001111",
                "310123199001019999",
                "3101********9999",
                null,
                null,
                null,
                "[\"ID_CARD\",\"PHYSICAL_CARD\"]",
                "<p>按年卡规则激活后使用。</p>"
        );

        when(lifecycleMapper.findScopedOrder("external-user-1", "MBR-TEST-001", "13800000000", null, true, "TKT202606220001"))
                .thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findAnnualCardsByOrder("TKT202606220001")).thenReturn(List.of(card));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of());

        OrderView view = service.detailForScope("external-user-1", "MBR-TEST-001", "13800000000", null, true, "TKT202606220001");

        assertThat(view.items()).singleElement()
                .satisfies(viewItem -> assertThat(viewItem.itemName()).isEqualTo("十周年限定单人年卡（购买人）"));
        assertThat(view.annualCards()).singleElement()
                .satisfies(annualCard -> assertThat(annualCard.get("viewerRole")).isEqualTo("BUYER"));
    }

    @Test
    void detailForScopeShouldMarkAnnualCardAsGifteeWhenViewerMatchesHolderIdCard() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OrderLifecycleMapper.OrderRow row = giftAnnualCardOrderRow();
        OrderLifecycleMapper.OrderItemRow item = giftAnnualCardOrderItem();
        OrderLifecycleMapper.AnnualCardAssetRow card = giftAnnualCardAssetRowForGiftee();

        when(lifecycleMapper.findScopedOrder("external-user-2", "MBR-TEST-002", null, "310123199001015678", true, "TKT202606220001"))
                .thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findAnnualCardsByOrder("TKT202606220001")).thenReturn(List.of(card));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of());

        OrderView view = service.detailForScope("external-user-2", "MBR-TEST-002", null, "310123199001015678", true, "TKT202606220001");

        assertThat(view.items()).singleElement()
                .satisfies(viewItem -> assertThat(viewItem.itemName()).isEqualTo("十周年限定单人年卡（赠送人）"));
        assertThat(view.annualCards()).singleElement()
                .satisfies(annualCard -> assertThat(annualCard.get("viewerRole")).isEqualTo("GIFTEE"));
    }

    @Test
    void detailForScopeShouldMarkBuyerWhenHolderIdCardMatchesButPhoneDiffers() {
        // 生产回归：购买人会员手机 15366055126，持卡人填 15618789180 但身份证与购买人档案一致，
        // 手机号不一致即为赠送，购买人视角必须显示（购买人）而非（自用）。
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT20260721170457186852228",
                "oJ5Oc5UMbUcTDRKo8tjXfbP2U14w",
                "WECHAT",
                "wx-test",
                "oJ5Oc5UMbUcTDRKo8tjXfbP2U14w",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "MINI_PROGRAM",
                "L1",
                99900L,
                0L,
                0L,
                0L,
                99900L,
                "quote-1",
                "promotion-1",
                "[]",
                "PAY20260721170457",
                "WAIT_USE",
                "NONE",
                "张信云",
                "15618789180",
                "",
                "{\"memberNo\":\"1260714777854448\",\"memberPhone\":\"15366055126\",\"certificateNo\":\"310230199610211466\"}",
                OffsetDateTime.of(2026, 7, 21, 17, 4, 57, 0, ZoneOffset.ofHours(8)),
                OffsetDateTime.of(2026, 7, 21, 17, 4, 50, 0, ZoneOffset.ofHours(8)),
                OffsetDateTime.of(2026, 7, 21, 17, 4, 57, 0, ZoneOffset.ofHours(8))
        );
        OrderLifecycleMapper.OrderItemRow item = giftAnnualCardOrderItem();
        OrderLifecycleMapper.AnnualCardAssetRow card = new OrderLifecycleMapper.AnnualCardAssetRow(
                "AC20260721170503",
                "HKPYP2026072117050398785223J",
                "TKT20260721170457186852228",
                "1",
                "11060",
                "十周年限定单人年卡",
                "11060_standard",
                "标准票",
                "PENDING_ACTIVATION",
                "张信云",
                "15618789180",
                "310230199610211466",
                "3102********1466",
                null,
                null,
                null,
                "[\"ID_CARD\",\"PHYSICAL_CARD\"]",
                "<p>按年卡规则激活后使用。</p>"
        );

        when(lifecycleMapper.findScopedOrder("oJ5Oc5UMbUcTDRKo8tjXfbP2U14w", "1260714777854448", "15366055126", "310230199610211466", true, "TKT20260721170457186852228"))
                .thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT20260721170457186852228")).thenReturn(List.of(item));
        when(lifecycleMapper.findAnnualCardsByOrder("TKT20260721170457186852228")).thenReturn(List.of(card));
        when(lifecycleMapper.findFulfillments("TKT20260721170457186852228", "TICKET", null)).thenReturn(List.of());

        OrderView view = service.detailForScope("oJ5Oc5UMbUcTDRKo8tjXfbP2U14w", "1260714777854448", "15366055126", "310230199610211466", true, "TKT20260721170457186852228");

        assertThat(view.items()).singleElement()
                .satisfies(viewItem -> assertThat(viewItem.itemName()).isEqualTo("十周年限定单人年卡（购买人）"));
        assertThat(view.annualCards()).singleElement()
                .satisfies(annualCard -> assertThat(annualCard.get("viewerRole")).isEqualTo("BUYER"));
    }

    @Test
    void detailForScopeShouldMarkGifteeWhenHolderPhoneEqualsOrderContactPhone() {
        // 赠送场景联系人手机号填的就是被赠送人；被赠送人查看时不能因 contactPhone 相等被误判为购买人+自用。
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 20, 10, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT202606220001",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "MINI_PROGRAM",
                "L1",
                99900L,
                0L,
                0L,
                0L,
                99900L,
                "quote-1",
                "promotion-1",
                "[]",
                "PAY202606220001",
                "WAIT_USE",
                "NONE",
                "李四",
                "13900001111",
                "",
                "{\"memberNo\":\"MBR-TEST-001\",\"memberPhone\":\"13800000000\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
        OrderLifecycleMapper.OrderItemRow item = giftAnnualCardOrderItem();
        OrderLifecycleMapper.AnnualCardAssetRow card = giftAnnualCardAssetRowForGiftee();

        when(lifecycleMapper.findScopedOrder("external-user-9", "MBR-TEST-009", "13900001111", null, true, "TKT202606220001"))
                .thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findAnnualCardsByOrder("TKT202606220001")).thenReturn(List.of(card));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of());

        OrderView view = service.detailForScope("external-user-9", "MBR-TEST-009", "13900001111", null, true, "TKT202606220001");

        assertThat(view.items()).singleElement()
                .satisfies(viewItem -> assertThat(viewItem.itemName()).isEqualTo("十周年限定单人年卡（赠送人）"));
        assertThat(view.annualCards()).singleElement()
                .satisfies(annualCard -> assertThat(annualCard.get("viewerRole")).isEqualTo("GIFTEE"));
    }

    private OrderLifecycleMapper.OrderRow giftAnnualCardOrderRow() {
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 20, 10, 0, 0, 0, ZoneOffset.ofHours(8));
        return new OrderLifecycleMapper.OrderRow(
                "TKT202606220001",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "MINI_PROGRAM",
                "L1",
                99900L,
                0L,
                0L,
                0L,
                99900L,
                "quote-1",
                "promotion-1",
                "[]",
                "PAY202606220001",
                "WAIT_USE",
                "NONE",
                "张三",
                "13800000000",
                "",
                "{\"memberNo\":\"MBR-TEST-001\",\"memberPhone\":\"13800000000\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
    }

    private OrderLifecycleMapper.OrderItemRow giftAnnualCardOrderItem() {
        return new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "11060",
                "TICKET",
                "十周年限定单人年卡",
                "annualPass",
                "brand",
                99900L,
                1,
                99900L,
                "{\"visitDate\":\"2026-07-20\",\"fulfillmentType\":\"ANNUAL_CARD_ASSET\",\"productType\":\"annualPass\",\"zhiyoubaoGoodsCode\":\"PST20161110078615\"}"
        );
    }

    private OrderLifecycleMapper.AnnualCardAssetRow giftAnnualCardAssetRow() {
        return new OrderLifecycleMapper.AnnualCardAssetRow(
                "AC202606250001",
                "HKPYP202606250001",
                "TKT202606220001",
                "LINE-1",
                "11060",
                "十周年限定单人年卡",
                "11060_standard",
                "标准票",
                "PENDING_ACTIVATION",
                "张三",
                "13800000000",
                "310123199001015678",
                "3101********5678",
                null,
                null,
                null,
                "[\"ID_CARD\",\"PHYSICAL_CARD\"]",
                "<p>按年卡规则激活后使用。</p>"
        );
    }

    private OrderLifecycleMapper.AnnualCardAssetRow giftAnnualCardAssetRowForGiftee() {
        return new OrderLifecycleMapper.AnnualCardAssetRow(
                "AC202606250002",
                "HKPYP202606250002",
                "TKT202606220001",
                "LINE-1",
                "11060",
                "十周年限定单人年卡",
                "11060_standard",
                "标准票",
                "PENDING_ACTIVATION",
                "李四",
                "13900001111",
                "310123199001015678",
                "3101********5678",
                null,
                null,
                null,
                "[\"ID_CARD\",\"PHYSICAL_CARD\"]",
                "<p>按年卡规则激活后使用。</p>"
        );
    }

    @Test
    void markPaymentStartedShouldBeIdempotentWhenPayNoAlreadyMatches() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 22, 10, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAYING", "PENDING", "NONE", now);

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of());

        OrderView view = service.markPaymentStarted(
                "external-user-1",
                "TKT202606220001",
                new com.example.hellokitty.common.order.OrderPaymentStartedRequest(
                        "PAY202606220001",
                        "WECHAT",
                        13600L
                )
        );

        assertThat(view.orderStatus()).isEqualTo("PAYING");
        assertThat(view.payNo()).isEqualTo("PAY202606220001");
        verify(lifecycleMapper, never()).updatePaymentStarted(any(), any(), any(), any(), eq(13600L));
        verify(lifecycleMapper, never()).insertStatusEvent(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void cancelShouldReleaseLocksAndPromotionForPayingOrder() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, mock(OrderThirdPartyService.class));
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 30, 23, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT202606220001",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "PAYING",
                "WECHAT",
                "WECHAT",
                "L3",
                13600L,
                0L,
                0L,
                0L,
                13600L,
                "quote-1",
                "promotion-1",
                "[\"CPN202606300001\"]",
                "PAY202606220001",
                "PENDING",
                "NONE",
                "张三",
                "13800000000",
                "",
                "{\"idCard\":\"310123199001015678\"}",
                now.plusMinutes(20),
                now.minusHours(1),
                now
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);

        OrderOperationResponse response = service.cancel(
                "external-user-1",
                "TKT202606220001",
                new OrderCancelRequest("USER_PAYMENT_CANCEL")
        );

        assertThat(response.status()).isEqualTo("CANCELED");
        verify(lifecycleMapper).updateStatus(
                eq("TKT202606220001"),
                eq(List.of("PENDING_PAYMENT", "PAYING")),
                eq("CANCELED"),
                eq("CANCELED"),
                eq(null),
                any()
        );
        verify(lifecycleMapper).updateInventoryLocks(
                "TKT202606220001",
                List.of("LOCKED"),
                "RELEASED",
                "USER_PAYMENT_CANCEL"
        );
        verify(promotionClient).release(argThat(payload ->
                "external-user-1".equals(payload.get("userId"))
                        && "promotion-1".equals(payload.get("promotionSnapshotNo"))
                        && "TKT202606220001".equals(payload.get("orderNo"))
                        && "USER_PAYMENT_CANCEL".equals(payload.get("reason"))
        ));
    }

    @Test
    void detailShouldNotRequireTicketVoucherImageForAnnualCardFulfillment() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 25, 18, 44, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "11060",
                "TICKET",
                "十周年单人年卡",
                "annualPass",
                "",
                100L,
                1,
                100L,
                "{\"fulfillmentType\":\"ANNUAL_CARD_ASSET\",\"productType\":\"annualPass\",\"categorySection\":\"annualPass\"}"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-AC-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "ANNUAL_CARD_ASSET",
                "WAIT_USE",
                "MEMBER",
                "HKPYP202606250001",
                "HKPYP202606250001",
                "{\"cardNo\":\"HKPYP202606250001\"}",
                null
        );
        OrderLifecycleMapper.AnnualCardAssetRow card = new OrderLifecycleMapper.AnnualCardAssetRow(
                "AC202606250001",
                "HKPYP202606250001",
                "TKT202606220001",
                "LINE-1",
                "11060",
                "十周年单人年卡",
                "11060_standard",
                "标准票",
                "PENDING_ACTIVATION",
                "张三",
                "13800000000",
                "310123199001015678",
                "3101********5678",
                null,
                null,
                null,
                "[\"ID_CARD\",\"PHYSICAL_CARD\"]",
                "<p>按年卡规则激活后使用。</p>"
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));
        when(lifecycleMapper.findAnnualCardsByOrder("TKT202606220001")).thenReturn(List.of(card));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).isEmpty();
        assertThat(view.annualCards())
                .singleElement()
                .satisfies(annualCard -> assertThat(annualCard.get("cardNo")).isEqualTo("HKPYP202606250001"));
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImage(any());
    }

    @Test
    void detailShouldReturnAnnualPassZhiyoubaoTicketCodeVoucherWithAnnualCard() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 21, 13, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "11060",
                "TICKET",
                "十周年限定单人年卡",
                "annualPass",
                "",
                99900L,
                1,
                99900L,
                "{\"fulfillmentType\":\"ANNUAL_CARD_ASSET\",\"productType\":\"annualPass\",\"categorySection\":\"annualPass\",\"zhiyoubaoGoodsCode\":\"PST20161110078615\"}"
        );
        OrderLifecycleMapper.FulfillmentRow annualAsset = new OrderLifecycleMapper.FulfillmentRow(
                "FF-AC-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "ANNUAL_CARD_ASSET",
                "WAIT_USE",
                "MEMBER",
                "HKPYP202607211314456989J223F",
                "HKPYP202607211314456989J223F",
                "{\"cardNo\":\"HKPYP202607211314456989J223F\"}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow zhiyoubaoCode = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-AC-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\",\"img\":\"/9j/QU5OVUFM=\"}}",
                null
        );
        OrderLifecycleMapper.AnnualCardAssetRow card = new OrderLifecycleMapper.AnnualCardAssetRow(
                "AC202607211314456989J222M",
                "HKPYP202607211314456989J223F",
                "TKT202606220001",
                "LINE-1",
                "11060",
                "十周年限定单人年卡",
                "11060_standard",
                "标准票",
                "PENDING_ACTIVATION",
                "张信云",
                "15366055126",
                "341181199001015615",
                "3411********5615",
                null,
                null,
                null,
                "[\"ID_CARD\",\"PHYSICAL_CARD\"]",
                "<p>按年卡规则激活后使用。</p>"
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(annualAsset, zhiyoubaoCode));
        when(lifecycleMapper.findAnnualCardsByOrder("TKT202606220001")).thenReturn(List.of(card));
        when(thirdPartyService.queryZhiyoubaoCodeImages("TKT202606220001"))
                .thenReturn(new ZhiyoubaoCodeImagesResponse(
                        "TKT202606220001",
                        "",
                        "",
                        List.of()
                ));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers())
                .singleElement()
                .satisfies(voucher -> assertThat(voucher.get("codeImage"))
                        .isEqualTo("data:image/jpeg;base64,/9j/QU5OVUFM="));
        assertThat(view.annualCards())
                .singleElement()
                .satisfies(annualCard -> assertThat(annualCard.get("cardNo")).isEqualTo("HKPYP202607211314456989J223F"));
    }

    @Test
    void detailShouldNotRequireCodeImageForLocalFastPassFulfillment() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 25, 18, 44, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "FAST-001",
                "TICKET",
                "快速通",
                "fastPass",
                "",
                8800L,
                1,
                8800L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"fastPass\",\"categorySection\":\"fastPass\"}"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-FAST-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "LOCAL_FAST_PASS_VOUCHER",
                "WAIT_USE",
                "LOCAL",
                "TK202606250001",
                "TK202606250001",
                "{\"fields\":{\"ticketCode\":\"TK202606250001\",\"voucherCode\":\"TK202606250001\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers())
                .singleElement()
                .satisfies(voucher -> {
                    assertThat(voucher.get("ticketCode")).isEqualTo("TK202606250001");
                    assertThat(voucher.get("qrCodePayload")).isEqualTo("TK202606250001");
                    assertThat(voucher.get("codeImage")).isEqualTo("");
                });
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImage(any());
    }


    @Test
    void detailShouldShowDoubleDayAndStandardVouchersViaShortLinkOrImage() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 14, 18, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow doubleDayItem = zhiyoubaoTicketItem(
                "LINE-1",
                "10940",
                "成人票（1日升级2日）",
                "doubleDay",
                "PST202501171026761"
        );
        OrderLifecycleMapper.OrderItemRow standardItem = zhiyoubaoTicketItem(
                "LINE-2",
                "11156",
                "暑期夜公园畅玩",
                "singleDay",
                "PST20141126001196"
        );
        OrderLifecycleMapper.FulfillmentRow doubleDayFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-DOUBLE-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow standardFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-STANDARD-1",
                "TKT202606220001",
                "LINE-2",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-2",
                "TKT202606220001-LINE-2",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-2\",\"img\":\"/9j/U1RBTkRBUkQ=\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(doubleDayItem, standardItem));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(doubleDayFulfillment, standardFulfillment));
        when(thirdPartyService.queryZhiyoubaoCodeImages("TKT202606220001"))
                .thenReturn(new ZhiyoubaoCodeImagesResponse(
                        "TKT202606220001",
                        "https://t.zhiyoubao.com/s/demo",
                        "https://ifdist.zhiyoubao.com/boss/showCheckNo.htm?demo",
                        List.of(new ZhiyoubaoCodeImageItem(
                                "成人票（1日升级2日）",
                                "1001",
                                "auth-1",
                                "assist-1",
                                "un_check",
                                "未检票",
                                "/9j/RE9VQkxF="
                        ))
                ));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).hasSize(2);
        assertThat(view.ticketVouchers().get(0).get("codeImage")).isEqualTo("data:image/jpeg;base64,/9j/RE9VQkxF=");
        // 标准票行不复用双日票短链首码，回退履约字段图。
        assertThat(view.ticketVouchers().get(1).get("codeImage")).isEqualTo("data:image/jpeg;base64,/9j/U1RBTkRBUkQ=");
        verify(thirdPartyService, times(1)).queryZhiyoubaoCodeImages("TKT202606220001");
    }


    @Test
    void detailShouldReturnShortLinkVoucherForPureDoubleDayOrder() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 14, 18, 30, 30, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = zhiyoubaoTicketItem(
                "LINE-1",
                "10940",
                "成人票（1日升级2日）",
                "doubleDay",
                "PST202501171026761"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-DOUBLE-ONLY-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));
        when(thirdPartyService.queryZhiyoubaoCodeImages("TKT202606220001"))
                .thenReturn(new ZhiyoubaoCodeImagesResponse(
                        "TKT202606220001",
                        "https://t.zhiyoubao.com/s/demo",
                        "https://ifdist.zhiyoubao.com/boss/showCheckNo.htm?demo",
                        List.of(new ZhiyoubaoCodeImageItem(
                                "成人票（1日升级2日）",
                                "1001",
                                "auth-1",
                                "assist-1",
                                "un_check",
                                "未检票",
                                "/9j/RE9VQkxF="
                        ))
                ));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers())
                .singleElement()
                .satisfies(voucher -> assertThat(voucher.get("codeImage"))
                        .isEqualTo("data:image/jpeg;base64,/9j/RE9VQkxF="));
        verify(thirdPartyService).queryZhiyoubaoCodeImages("TKT202606220001");
    }


    @Test
    void detailShouldAssignDistinctShortLinkCodesToSameLineFulfillments() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 29, 11, 10, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PART_USED", "PART_USED", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = zhiyoubaoTicketItem(
                "1",
                "10943",
                "当日成人票（1日升级2日）",
                "doubleDay",
                "PST202607091174328"
        );
        // 历史缺陷：同行两张履约都只缓存了同一张首码，详情应补拉并按履约下标一对一拆分。
        String staleShortLinkPayload = "{\"shortLinkCodes\":{\"items\":[{\"title\":\"当日成人票（1日升级2日）\","
                + "\"assistCheckNo\":\"8254089153918\",\"checkStatus\":\"checked\",\"codeImage\":\"/9j/Q09ERTA=\"}]},"
                + "\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-1\"}}";
        OrderLifecycleMapper.FulfillmentRow first = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-QTY2-1",
                "TKT202606220001",
                "1",
                "TICKET",
                "TICKET_CODE",
                "FULFILLED",
                "ZHIYOUBAO",
                "TKT202606220001-1",
                "TKT202606220001-1-1",
                staleShortLinkPayload,
                null
        );
        OrderLifecycleMapper.FulfillmentRow second = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-QTY2-2",
                "TKT202606220001",
                "1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-1",
                "TKT202606220001-1-2",
                staleShortLinkPayload,
                null
        );
        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(first, second));
        when(thirdPartyService.queryZhiyoubaoCodeImages("TKT202606220001"))
                .thenReturn(new ZhiyoubaoCodeImagesResponse(
                        "TKT202606220001",
                        "https://t.zhiyoubao.com/s/NE0hTS",
                        "https://ifdist.zhiyoubao.com/boss/showCheckNo.htm?demo",
                        List.of(
                                new ZhiyoubaoCodeImageItem(
                                        "当日成人票（1日升级2日）",
                                        "4487385418",
                                        "auth-1",
                                        "8254089153918",
                                        "checked",
                                        "已检票",
                                        "/9j/Q09ERTA="
                                ),
                                new ZhiyoubaoCodeImageItem(
                                        "当日成人票（1日升级2日）",
                                        "4487385418",
                                        "auth-2",
                                        "8254059494918",
                                        "un_check",
                                        "未检票",
                                        "/9j/Q09ERTI="
                                )
                        )
                ));
        when(lifecycleMapper.updateFulfillmentFromCallback(any(), any(), any(), any(), any())).thenReturn(1);

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).hasSize(2);
        assertThat(view.ticketVouchers())
                .extracting(voucher -> String.valueOf(((Map<?, ?>) voucher.get("rawFields")).get("assistCheckNo")))
                .containsExactly("8254089153918", "8254059494918");
        assertThat(view.ticketVouchers().get(0).get("codeImage")).isEqualTo("data:image/jpeg;base64,/9j/Q09ERTA=");
        assertThat(view.ticketVouchers().get(1).get("codeImage")).isEqualTo("data:image/jpeg;base64,/9j/Q09ERTI=");
        verify(thirdPartyService, times(1)).queryZhiyoubaoCodeImages("TKT202606220001");
    }

    @Test
    void detailShouldShowUsedWhenFulfillmentFulfilledButShortLinkStillUnchecked() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 9, 1, 14, 20, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PART_USED", "PART_USED", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐",
                "package",
                "brand",
                108800L,
                1,
                108800L,
                "{\"productType\":\"package\",\"visitDate\":\"2026-09-01\"}"
        );
        OrderLifecycleMapper.FulfillmentRow used = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-1",
                "TKT202606220001",
                "1",
                "TICKET",
                "TICKET_CODE",
                "FULFILLED",
                "ZHIYOUBAO",
                "TKT202606220001-1",
                "TKT202606220001-1-1",
                "{\"shortLinkCodes\":{\"items\":["
                        + "{\"title\":\"成人票\",\"assistCheckNo\":\"a1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTE=\"},"
                        + "{\"title\":\"成人票\",\"assistCheckNo\":\"a2\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTI=\"},"
                        + "{\"title\":\"儿童票\",\"assistCheckNo\":\"c1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QzE=\"}"
                        + "]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"usedNum\":\"1\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow unused = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-2",
                "TKT202606220001",
                "1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-1",
                "TKT202606220001-1-2",
                used.voucherPayload(),
                null
        );
        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(used, unused));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).hasSize(2);
        assertThat(view.ticketVouchers().get(0).get("ticketStatus")).isEqualTo("USED");
        assertThat(view.ticketVouchers().get(0).get("usedNum")).isEqualTo(1);
        assertThat(view.ticketVouchers().get(1).get("ticketStatus")).isEqualTo("WAIT_USE");
        assertThat(view.ticketVouchers().get(1).get("usedNum")).isEqualTo(0);
    }


    @Test
    void detailShouldShowComboDoubleDayVoucherFromShortLinkCodes() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 14, 18, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-SUMMER-PC-2D",
                "TICKET",
                "暑期亲子票(2日)",
                "combo",
                "brand",
                29900L,
                1,
                29900L,
                "{\"visitDate\":\"2026-07-20\",\"productCode\":\"HKP-PKG-SUMMER-PC-2D\",\"productType\":\"combo\",\"dayMode\":\"doubleDay\",\"packagePersonCount\":\"2\",\"packageComposition\":\"成人×1,儿童×1\",\"zhiyoubaoGoodsCode\":\"PST20240911970224\"}"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-COMBO-2D-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"shortLinkCodes\":{\"items\":[{\"title\":\"成人\",\"assistCheckNo\":\"a1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/Q09NQk8=\"},{\"title\":\"儿童\",\"assistCheckNo\":\"c1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/Q0hJTEQ=\"}]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).hasSize(2);
        assertThat(view.ticketVouchers().get(0).get("codeImage")).isEqualTo("data:image/jpeg;base64,/9j/Q09NQk8=");
        assertThat(view.ticketVouchers().get(1).get("codeImage")).isEqualTo("data:image/jpeg;base64,/9j/Q0hJTEQ=");
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImages(any());
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImage(any());
    }


    @Test
    void detailShouldShowComboSameDayVoucherFromPersistedShortLinkCodes() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 21, 9, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-SUMMER-FAM-SAME",
                "TICKET",
                "当日暑期家庭票(1日升级2日)",
                "combo",
                "brand",
                39900L,
                1,
                39900L,
                "{\"visitDate\":\"2026-07-21\",\"productCode\":\"HKP-PKG-SUMMER-FAM-SAME\",\"productType\":\"combo\",\"dayMode\":\"sameDay\",\"packagePersonCount\":\"3\",\"packageComposition\":\"成人×2,儿童×1\",\"zhiyoubaoGoodsCode\":\"PST202607091174328\"}"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-COMBO-SAME-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"shortLinkCodes\":{\"items\":[{\"title\":\"成人票\",\"assistCheckNo\":\"a1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/Q09NQk9TQU1F=\"}]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers())
                .singleElement()
                .satisfies(voucher -> assertThat(voucher.get("codeImage"))
                        .isEqualTo("data:image/jpeg;base64,/9j/Q09NQk9TQU1F="));
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImages(any());
    }

    @Test
    void detailShouldExpandComboPackageCompositionTitles() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 21, 9, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-SUMMER-FAM-SAME",
                "TICKET",
                "当日暑期家庭票(1日升级2日)",
                "combo",
                "brand",
                39900L,
                1,
                39900L,
                "{\"visitDate\":\"2026-07-21\",\"productCode\":\"HKP-PKG-SUMMER-FAM-SAME\",\"productType\":\"combo\",\"dayMode\":\"sameDay\",\"packagePersonCount\":\"3\",\"packageComposition\":\"成人×2,儿童×1\",\"zhiyoubaoGoodsCode\":\"PST202607091174328\"}"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-LOCAL-COMBO-TITLE-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "LOCAL_FAST_PASS_VOUCHER",
                "WAIT_USE",
                "LOCAL",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"},\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"combo\"}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        // 本地履约无智游宝入园码图时，套餐仍按组成拆成成人/儿童标题行。
        assertThat(view.ticketVouchers()).satisfiesAnyOf(
                vouchers -> assertThat(vouchers).isEmpty(),
                vouchers -> assertThat(vouchers).allSatisfy(voucher ->
                        assertThat(String.valueOf(voucher.get("codeImage"))).isNullOrEmpty())
        );
        assertThat(view.items()).extracting(OrderItemView::itemName)
                .containsExactly(
                        "当日暑期家庭票(1日升级2日)-成人",
                        "当日暑期家庭票(1日升级2日)-成人",
                        "当日暑期家庭票(1日升级2日)-儿童"
                );
        assertThat(view.items()).extracting(OrderItemView::quantity).containsExactly(1, 1, 1);
    }

    @Test
    void detailShouldAlignComboItemsToShortLinkVoucherRoleTitles() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 21, 9, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-SUMMER-FAM-SAME",
                "TICKET",
                "当日暑期家庭票(1日升级2日)",
                "combo",
                "brand",
                39900L,
                1,
                39900L,
                "{\"visitDate\":\"2026-07-21\",\"productCode\":\"HKP-PKG-SUMMER-FAM-SAME\",\"productType\":\"combo\",\"dayMode\":\"sameDay\",\"packagePersonCount\":\"3\",\"packageComposition\":\"成人×2,儿童×1\",\"zhiyoubaoGoodsCode\":\"PST202607091174328\"}"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-COMBO-COLLAPSE-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"shortLinkCodes\":{\"items\":["
                        + "{\"title\":\"2026年暑期套票二日成人票\",\"assistCheckNo\":\"a1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTE=\"},"
                        + "{\"title\":\"2026年暑期套票二日儿童票\",\"assistCheckNo\":\"c1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QzE=\"},"
                        + "{\"title\":\"2026年暑期套票二日成人票A\",\"assistCheckNo\":\"a2\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTI=\"}"
                        + "]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.items()).extracting(OrderItemView::itemName)
                .containsExactly(
                        "当日暑期家庭票(1日升级2日)-成人",
                        "当日暑期家庭票(1日升级2日)-儿童",
                        "当日暑期家庭票(1日升级2日)-成人"
                );
        assertThat(view.items()).extracting(OrderItemView::lineNo)
                .containsExactly("LINE-1#1", "LINE-1#2", "LINE-1#3");
        assertThat(view.ticketVouchers()).hasSize(3);
        assertThat(view.ticketVouchers())
                .extracting(voucher -> String.valueOf(voucher.get("productName")))
                .containsExactly(
                        "当日暑期家庭票(1日升级2日)-成人",
                        "当日暑期家庭票(1日升级2日)-儿童",
                        "当日暑期家庭票(1日升级2日)-成人"
                );
        assertThat(view.ticketVouchers())
                .extracting(voucher -> String.valueOf(voucher.get("lineNo")))
                .containsExactly("LINE-1#1", "LINE-1#2", "LINE-1#3");
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImages(any());
    }

    @Test
    void detailShouldKeepImagelessChildTicketAfterAdultCodesAreUsed() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 9, 25, 12, 13, 53, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PART_USED", "PART_USED", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "HKP-PKG-SUMMER-FAM-2D",
                "TICKET",
                "暑期家庭票",
                "package",
                "brand",
                108800L,
                1,
                108800L,
                "{\"visitDate\":\"2026-09-25\",\"productCode\":\"HKP-PKG-SUMMER-FAM-2D\",\"productType\":\"package\",\"packageComposition\":\"成人×2,儿童×1\"}"
        );
        String shortLinks = "{\"shortLinkCodes\":{\"items\":["
                + "{\"title\":\"当日成人票（2日票）\",\"assistCheckNo\":\"8257378092118\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTE=\"},"
                + "{\"title\":\"当日成人票（2日票）\",\"assistCheckNo\":\"8257310150718\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTI=\"},"
                + "{\"title\":\"当日儿童票（2日票）\",\"assistCheckNo\":\"8257426744618\",\"checkStatus\":\"checked\",\"codeImage\":\"/9j/QzE=\"}"
                + "]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"goodsName\":\"%s\",\"subOrderCode\":\"%s\"}}";
        OrderLifecycleMapper.FulfillmentRow adultOne = new OrderLifecycleMapper.FulfillmentRow(
                "FF-1", "TKT202606220001", "1", "TICKET", "TICKET_CODE", "FULFILLED", "ZHIYOUBAO",
                "TKT202606220001-1-1", "TKT202606220001-1-1",
                shortLinks.formatted("当日成人票（2日票）", "TKT202606220001-1-1"), null);
        OrderLifecycleMapper.FulfillmentRow adultTwo = new OrderLifecycleMapper.FulfillmentRow(
                "FF-2", "TKT202606220001", "1", "TICKET", "TICKET_CODE", "FULFILLED", "ZHIYOUBAO",
                "TKT202606220001-1-2", "TKT202606220001-1-2",
                shortLinks.formatted("当日成人票（2日票）", "TKT202606220001-1-2"), null);
        OrderLifecycleMapper.FulfillmentRow child = new OrderLifecycleMapper.FulfillmentRow(
                "FF-3", "TKT202606220001", "1", "TICKET", "TICKET_CODE", "WAIT_USE", "ZHIYOUBAO",
                "TKT202606220001-1-3", "TKT202606220001-1-3",
                shortLinks.formatted("当日儿童票（2日票）", "TKT202606220001-1-3"), null);

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(adultOne, adultTwo, child));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).hasSize(3);
        assertThat(view.ticketVouchers())
                .extracting(voucher -> String.valueOf(((Map<?, ?>) voucher.get("rawFields")).get("assistCheckNo")))
                .containsExactly("8257378092118", "8257310150718", "8257426744618");
        assertThat(view.ticketVouchers())
                .extracting(voucher -> String.valueOf(voucher.get("ticketStatus")))
                .containsExactly("USED", "USED", "WAIT_USE");
    }

    @Test
    void detailShouldHideTicketCodeImageWhenRefundedWithoutBackfill() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 21, 9, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("REFUNDED", "REFUNDED", "REFUNDED", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-SUMMER-FAM-SAME",
                "TICKET",
                "当日暑期家庭票(1日升级2日)",
                "combo",
                "brand",
                39900L,
                1,
                39900L,
                "{\"visitDate\":\"2026-07-21\",\"productCode\":\"HKP-PKG-SUMMER-FAM-SAME\",\"productType\":\"combo\",\"dayMode\":\"sameDay\",\"packagePersonCount\":\"3\",\"packageComposition\":\"成人×2,儿童×1\",\"zhiyoubaoGoodsCode\":\"PST202607091174328\"}"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-COMBO-REFUND-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "REFUNDED",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"shortLinkCodes\":{\"items\":["
                        + "{\"title\":\"成人票\",\"assistCheckNo\":\"a1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTE=\"},"
                        + "{\"title\":\"儿童票\",\"assistCheckNo\":\"c1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QzE=\"},"
                        + "{\"title\":\"成人票A\",\"assistCheckNo\":\"a2\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTI=\"}"
                        + "]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).hasSize(3);
        assertThat(view.ticketVouchers())
                .allSatisfy(voucher -> {
                    assertThat(voucher.get("ticketStatus")).isEqualTo("REFUNDED");
                    assertThat(voucher.get("codeImage")).isEqualTo("");
                });
        assertThat(view.items()).extracting(OrderItemView::itemName)
                .containsExactlyInAnyOrder(
                        "当日暑期家庭票(1日升级2日)-成人",
                        "当日暑期家庭票(1日升级2日)-儿童",
                        "当日暑期家庭票(1日升级2日)-成人"
                );
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImages(any());
        verify(lifecycleMapper, never()).updateFulfillmentFromCallback(any(), any(), any(), any(), any());
    }

    @Test
    void detailShouldHideTicketCodeImageWhenRefundApplicationPendingForTicketOnly() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 24, 12, 51, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = zhiyoubaoTicketItem(
                "LINE-1",
                "11156",
                "当日暑期亲子票",
                "combo",
                "PFT202511271135969"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-PENDING-REFUND-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"shortLinkCodes\":{\"items\":[{\"title\":\"成人\",\"assistCheckNo\":\"a1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTE=\"},{\"title\":\"儿童\",\"assistCheckNo\":\"c1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QzE=\"}]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );
        OrderLifecycleMapper.AftersaleApplicationRow application = new OrderLifecycleMapper.AftersaleApplicationRow(
                "AFTERSALE_PENDING_1",
                "pendingReview",
                "{\"requestedAmount\":29900,\"aftersaleStatus\":\"pendingReview\"}",
                updatedAt,
                updatedAt
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));
        when(lifecycleMapper.findLatestRefundApplication("TKT202606220001")).thenReturn(application);

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        // 纯门票退款申请中：隐藏二维码（清空码图），兼容小程序不改前端。
        assertThat(view.ticketVouchers()).hasSize(2);
        assertThat(view.ticketVouchers())
                .allSatisfy(voucher -> {
                    assertThat(voucher.get("ticketStatus")).isEqualTo("退款中");
                    assertThat(voucher.get("codeScanEnabled")).isEqualTo(false);
                    assertThat(voucher.get("codeImageDisabled")).isEqualTo(true);
                    assertThat(voucher.get("codeImage")).isEqualTo("");
                });
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImages(any());
    }

    @Test
    void detailShouldKeepDisabledImagesForMixedFastPassAndTicketWhenRefundPending() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 30, 10, 17, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow ticketItem = zhiyoubaoTicketItem(
                "LINE-1",
                "10940",
                "当日成人票",
                "doubleDay",
                "PST202501171026761"
        );
        OrderLifecycleMapper.OrderItemRow fastPassItem = new OrderLifecycleMapper.OrderItemRow(
                "LINE-2",
                "TICKET_FAST_PASS_RAFT",
                "TICKET",
                "欢乐漂流天使速享卡",
                "fastPass",
                "",
                4800L,
                1,
                4800L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"fastPass\",\"categorySection\":\"fastPass\"}"
        );
        OrderLifecycleMapper.FulfillmentRow ticketFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"shortLinkCodes\":{\"items\":[{\"title\":\"成人\",\"assistCheckNo\":\"a1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTE=\"}]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow fastPassFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-FAST-1",
                "TKT202606220001",
                "LINE-2",
                "TICKET",
                "LOCAL_FAST_PASS_VOUCHER",
                "WAIT_USE",
                "LOCAL",
                "TK202607300001",
                "TK202607300001",
                "{\"fields\":{\"ticketCode\":\"TK202607300001\",\"voucherCode\":\"TK202607300001\",\"codeImage\":\"iVBORw0KGgo=\"}}",
                null
        );
        OrderLifecycleMapper.AftersaleApplicationRow application = new OrderLifecycleMapper.AftersaleApplicationRow(
                "AFTERSALE_MIXED_1",
                "pendingReview",
                "{\"requestedAmount\":19900,\"aftersaleStatus\":\"pendingReview\"}",
                updatedAt,
                updatedAt
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(ticketItem, fastPassItem));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(ticketFulfillment, fastPassFulfillment));
        when(lifecycleMapper.findLatestRefundApplication("TKT202606220001")).thenReturn(application);

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).hasSize(2);
        assertThat(view.ticketVouchers())
                .allSatisfy(voucher -> {
                    assertThat(voucher.get("ticketStatus")).isEqualTo("退款中");
                    assertThat(voucher.get("codeScanEnabled")).isEqualTo(false);
                    assertThat(voucher.get("codeImageDisabled")).isEqualTo(true);
                    assertThat(String.valueOf(voucher.get("codeImage"))).isNotBlank();
                });
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImages(any());
    }

    @Test
    void detailShouldKeepDisabledImagesForMixedFastPassAndTicketWhenRefunded() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 30, 11, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("REFUNDED", "REFUNDED", "REFUNDED", updatedAt);
        OrderLifecycleMapper.OrderItemRow ticketItem = zhiyoubaoTicketItem(
                "LINE-1",
                "10940",
                "当日成人票",
                "doubleDay",
                "PST202501171026761"
        );
        OrderLifecycleMapper.OrderItemRow fastPassItem = new OrderLifecycleMapper.OrderItemRow(
                "LINE-2",
                "TICKET_FAST_PASS_RAFT",
                "TICKET",
                "欢乐漂流天使速享卡",
                "fastPass",
                "",
                4800L,
                1,
                4800L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"fastPass\",\"categorySection\":\"fastPass\"}"
        );
        OrderLifecycleMapper.FulfillmentRow ticketFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "REFUNDED",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"shortLinkCodes\":{\"items\":[{\"title\":\"成人\",\"assistCheckNo\":\"a1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTE=\"}]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow fastPassFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-FAST-1",
                "TKT202606220001",
                "LINE-2",
                "TICKET",
                "LOCAL_FAST_PASS_VOUCHER",
                "REFUNDED",
                "LOCAL",
                "TK202607300001",
                "TK202607300001",
                "{\"fields\":{\"ticketCode\":\"TK202607300001\",\"voucherCode\":\"TK202607300001\",\"codeImage\":\"iVBORw0KGgo=\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(ticketItem, fastPassItem));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(ticketFulfillment, fastPassFulfillment));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).hasSize(2);
        assertThat(view.ticketVouchers())
                .allSatisfy(voucher -> {
                    assertThat(voucher.get("ticketStatus")).isEqualTo("REFUNDED");
                    assertThat(voucher.get("codeScanEnabled")).isEqualTo(false);
                    assertThat(voucher.get("codeImageDisabled")).isEqualTo(true);
                    assertThat(String.valueOf(voucher.get("codeImage"))).isNotBlank();
                });
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImages(any());
    }

    @Test
    void detailShouldKeepDisabledImagesForMixedFastPassAndAnnualCardWhenRefundPending() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 30, 12, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow annualItem = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "11060",
                "TICKET",
                "十周年限定单人年卡",
                "annualPass",
                "",
                99900L,
                1,
                99900L,
                "{\"fulfillmentType\":\"ANNUAL_CARD_ASSET\",\"productType\":\"annualPass\",\"categorySection\":\"annualPass\",\"zhiyoubaoGoodsCode\":\"PST20161110078615\"}"
        );
        OrderLifecycleMapper.OrderItemRow fastPassItem = new OrderLifecycleMapper.OrderItemRow(
                "LINE-2",
                "TICKET_FAST_PASS_RAFT",
                "TICKET",
                "欢乐漂流天使速享卡",
                "fastPass",
                "",
                4800L,
                1,
                4800L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"fastPass\",\"categorySection\":\"fastPass\"}"
        );
        OrderLifecycleMapper.FulfillmentRow annualAsset = new OrderLifecycleMapper.FulfillmentRow(
                "FF-AC-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "ANNUAL_CARD_ASSET",
                "WAIT_USE",
                "MEMBER",
                "HKPYP202607300001",
                "HKPYP202607300001",
                "{\"cardNo\":\"HKPYP202607300001\"}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow annualZhiyoubao = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-AC-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\",\"img\":\"/9j/QU5OVUFM=\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow fastPassFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-FAST-1",
                "TKT202606220001",
                "LINE-2",
                "TICKET",
                "LOCAL_FAST_PASS_VOUCHER",
                "WAIT_USE",
                "LOCAL",
                "TK202607300002",
                "TK202607300002",
                "{\"fields\":{\"ticketCode\":\"TK202607300002\",\"voucherCode\":\"TK202607300002\",\"codeImage\":\"iVBORw0KGgo=\"}}",
                null
        );
        OrderLifecycleMapper.AftersaleApplicationRow application = new OrderLifecycleMapper.AftersaleApplicationRow(
                "AFTERSALE_ANNUAL_FAST_1",
                "pendingReview",
                "{\"requestedAmount\":104700,\"aftersaleStatus\":\"pendingReview\"}",
                updatedAt,
                updatedAt
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(annualItem, fastPassItem));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(annualAsset, annualZhiyoubao, fastPassFulfillment));
        when(lifecycleMapper.findLatestRefundApplication("TKT202606220001")).thenReturn(application);
        when(thirdPartyService.queryZhiyoubaoCodeImages("TKT202606220001"))
                .thenReturn(new ZhiyoubaoCodeImagesResponse(
                        "TKT202606220001",
                        "",
                        "",
                        List.of()
                ));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        // 年卡智游宝码 + 快速通：退款申请中保留码图灰显，可左右滑。
        assertThat(view.ticketVouchers()).hasSize(2);
        assertThat(view.ticketVouchers())
                .allSatisfy(voucher -> {
                    assertThat(voucher.get("ticketStatus")).isEqualTo("退款中");
                    assertThat(voucher.get("codeScanEnabled")).isEqualTo(false);
                    assertThat(voucher.get("codeImageDisabled")).isEqualTo(true);
                    assertThat(String.valueOf(voucher.get("codeImage"))).isNotBlank();
                });
    }

    @Test
    void detailShouldOnlyDisableRefundedVoucherWhenPartRefundedMixedOrder() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 30, 13, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PART_REFUNDED", "WAIT_USE", "PART_REFUNDED", updatedAt);
        OrderLifecycleMapper.OrderItemRow ticketItem = zhiyoubaoTicketItem(
                "LINE-1",
                "10940",
                "当日成人票",
                "doubleDay",
                "PST202501171026761"
        );
        OrderLifecycleMapper.OrderItemRow fastPassItem = new OrderLifecycleMapper.OrderItemRow(
                "LINE-2",
                "TICKET_FAST_PASS_RAFT",
                "TICKET",
                "欢乐漂流天使速享卡",
                "fastPass",
                "",
                4800L,
                1,
                4800L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"fastPass\",\"categorySection\":\"fastPass\"}"
        );
        OrderLifecycleMapper.FulfillmentRow ticketFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "REFUNDED",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"shortLinkCodes\":{\"items\":[{\"title\":\"成人\",\"assistCheckNo\":\"a1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTE=\"}]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow fastPassFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-FAST-1",
                "TKT202606220001",
                "LINE-2",
                "TICKET",
                "LOCAL_FAST_PASS_VOUCHER",
                "WAIT_USE",
                "LOCAL",
                "TK202607300003",
                "TK202607300003",
                "{\"fields\":{\"ticketCode\":\"TK202607300003\",\"voucherCode\":\"TK202607300003\",\"codeImage\":\"iVBORw0KGgo=\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(ticketItem, fastPassItem));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(ticketFulfillment, fastPassFulfillment));
        when(lifecycleMapper.findLatestRefundApplication("TKT202606220001")).thenReturn(null);

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).hasSize(2);
        assertThat(view.ticketVouchers())
                .filteredOn(voucher -> "LINE-1#1".equals(String.valueOf(voucher.get("lineNo")))
                        || String.valueOf(voucher.get("codeImage")).contains("QTE"))
                .allSatisfy(voucher -> {
                    assertThat(voucher.get("ticketStatus")).isEqualTo("REFUNDED");
                    assertThat(voucher.get("codeImageDisabled")).isEqualTo(true);
                    assertThat(String.valueOf(voucher.get("codeImage"))).isNotBlank();
                });
        assertThat(view.ticketVouchers())
                .filteredOn(voucher -> "TK202607300003".equals(String.valueOf(voucher.get("ticketCode"))))
                .singleElement()
                .satisfies(voucher -> {
                    assertThat(voucher.get("ticketStatus")).isEqualTo("WAIT_USE");
                    assertThat(voucher.get("codeImageDisabled")).isNull();
                    assertThat(String.valueOf(voucher.get("codeImage"))).isNotBlank();
                });
    }

    @Test
    void detailShouldBackfillShortLinkForClosedTicketOrderWhenMissing() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 21, 9, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("CLOSED", "CLOSED", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = zhiyoubaoTicketItem(
                "LINE-1",
                "11156",
                "暑期夜公园畅玩",
                "singleDay",
                "PST20141126001196"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-CLOSED-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "CLOSED",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));
        when(thirdPartyService.queryZhiyoubaoCodeImages("TKT202606220001"))
                .thenReturn(new ZhiyoubaoCodeImagesResponse(
                        "TKT202606220001",
                        "https://t.zhiyoubao.com/s/demo",
                        "https://ifdist.zhiyoubao.com/boss/showCheckNo.htm?demo",
                        List.of(new ZhiyoubaoCodeImageItem(
                                "夜公园",
                                "1001",
                                "auth-1",
                                "assist-1",
                                "un_check",
                                "未检票",
                                "/9j/Q0xPU0VE="
                        ))
                ));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers()).hasSize(1);
        assertThat(view.ticketVouchers().get(0).get("codeImage"))
                .isEqualTo("data:image/jpeg;base64,/9j/Q0xPU0VE=");
        verify(thirdPartyService).queryZhiyoubaoCodeImages("TKT202606220001");
        verify(lifecycleMapper).updateFulfillmentFromCallback(eq("FF-ZYB-CLOSED-1"), any(), any(), any(), any());
    }

    @Test
    void listShouldOmitTicketVouchersEvenWhenShortLinkCodesPersisted() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 21, 9, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "11156",
                "TICKET",
                "暑期夜公园畅玩",
                "ticket",
                "brand",
                13600L,
                1,
                13600L,
                "{\"visitDate\":\"2026-07-14\",\"productCode\":\"11156\",\"productType\":\"singleDay\","
                        + "\"imageUrl\":\"https://cdn.example/night.jpg\","
                        + "\"usageInstructionHtml\":\"<p>很长的入园须知</p>\","
                        + "\"travelers\":\"[{\\\"name\\\":\\\"张三\\\"}]\","
                        + "\"ticketBenefitsJson\":\"[{\\\"title\\\":\\\"权益\\\"}]\","
                        + "\"zhiyoubaoGoodsCode\":\"PST20141126001196\"}"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-LIST-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"shortLinkCodes\":{\"items\":[{\"title\":\"夜公园\",\"assistCheckNo\":\"a1\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/TElTVA==\"}]},\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );

        when(lifecycleMapper.countUserOrders(eq("external-user-1"), eq("TICKET"), any(), any())).thenReturn(1L);
        when(lifecycleMapper.findUserOrderNos(eq("external-user-1"), eq("TICKET"), any(), any(), eq(20), eq(0)))
                .thenReturn(List.of("TKT202606220001"));
        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));

        OrderPageResult<OrderView> page = service.list("external-user-1", "TICKET", 1, 20);

        assertThat(page.list()).singleElement().satisfies(order -> {
            assertThat(order.orderNo()).isEqualTo("TKT202606220001");
            assertThat(order.ticketVouchers()).isEmpty();
            assertThat(order.annualCards()).isEmpty();
            assertThat(order.items()).isNotEmpty();
            assertThat(order.items().get(0).attributes())
                    .containsEntry("imageUrl", "https://cdn.example/night.jpg")
                    .containsEntry("visitDate", "2026-07-14")
                    .doesNotContainKeys("usageInstructionHtml", "travelers", "ticketBenefitsJson", "zhiyoubaoGoodsCode");
        });
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImages(any());
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImage(any());
        verify(lifecycleMapper, never()).findAnnualCardsByOrder(any());
    }

    @Test
    void statusSnapshotShouldRetainDoubleDayUsageWithoutVoucherCodes() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 14, 18, 30, 35, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-DOUBLE-SNAPSHOT-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"fields\":{\"ticketCode\":\"TICKET-CODE-1\",\"voucherCode\":\"VOUCHER-CODE-1\",\"usedNum\":\"1\",\"totalNum\":\"2\",\"img\":\"/9j/RE9VQkxFREFZ\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));

        OrderStatusSnapshotView snapshot = service.statusSnapshot("external-user-1", "TKT202606220001");

        assertThat(snapshot.ticketVouchersSummary())
                .singleElement()
                .satisfies(summary -> {
                    assertThat(summary.ticketCode()).isEmpty();
                    assertThat(summary.voucherCode()).isEmpty();
                    assertThat(summary.ticketStatus()).isEqualTo("WAIT_USE");
                    assertThat(summary.usedNum()).isEqualTo(1);
                    assertThat(summary.totalNum()).isEqualTo(2);
                });
    }

    @Test
    void detailShouldStillRequireDoubleDayFulfillment() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderThirdPartyService.class)
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 14, 18, 30, 40, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = zhiyoubaoTicketItem(
                "LINE-1",
                "10940",
                "成人票（1日升级2日）",
                "doubleDay",
                "PST202501171026761"
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of());

        assertThatThrownBy(() -> service.detail("external-user-1", "TKT202606220001"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ORDER_TICKET_VOUCHER_NOT_FOUND");
    }

    @Test
    void detailShouldKeepHistoricalSameDayVoucherVisible() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 14, 18, 31, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow historicalItem = zhiyoubaoTicketItem(
                "LINE-1",
                "10944",
                "当日儿童票",
                "sameDay",
                "PST20240911970234"
        );
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-HISTORICAL-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\",\"img\":\"/9j/SElTVE9SSUNBTA==\"}}",
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(historicalItem));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers())
                .singleElement()
                .satisfies(voucher -> assertThat(voucher.get("codeImage"))
                        .isEqualTo("data:image/jpeg;base64,/9j/SElTVE9SSUNBTA=="));
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImage(any());
    }

    @Test
    void detailShouldExposeOnlyZhiyoubaoReturnedImageWithoutSubOrder() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 14, 13, 1, 48, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-NO-SUB-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001",
                "TKT202606220001",
                """
                        {"ticketCode":"TKT202606220001","voucherCode":"TKT202606220001","qrCodePayload":"TKT202606220001","fields":{"orderCode":"TKT202606220001","ticketCode":"TKT202606220001","voucherCode":"TKT202606220001","qrCodePayload":"TKT202606220001","qrCodeUrl":"https://invalid.example/qr","codeImage":"LOCAL_GENERATED_IMAGE","assistCheckNo":"LOCAL_CHECK_CODE","img":"/9j/QUJDRA=="}}
                        """,
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(zhiyoubaoTicketItem()));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers())
                .singleElement()
                .satisfies(voucher -> {
                    assertThat(voucher.get("ticketCode")).isEqualTo("");
                    assertThat(voucher.get("voucherCode")).isEqualTo("");
                    assertThat(voucher.get("qrCodePayload")).isEqualTo("");
                    assertThat(voucher.get("qrCodeUrl")).isEqualTo("");
                    assertThat(voucher.get("codeImage")).isEqualTo("data:image/jpeg;base64,/9j/QUJDRA==");
                    assertThat(voucher.get("qrImage")).isNull();
                    @SuppressWarnings("unchecked")
                    Map<String, String> rawFields = (Map<String, String>) voucher.get("rawFields");
                    assertThat(rawFields.get("img")).isEqualTo("/9j/QUJDRA==");
                    assertThat(rawFields)
                            .doesNotContainKeys(
                                    "ticketCode",
                                    "voucherCode",
                                    "qrCodePayload",
                                    "qrCodeUrl",
                                    "codeImage",
                                    "assistCheckNo"
                            );
                });
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImage(any());
    }

    @Test
    void detailShouldQueryZhiyoubaoImageByParentOrderForChildFulfillment() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 14, 13, 3, 49, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        String childOrderCode = "TKT202606220001-LINE-1-1";
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-CHILD-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                childOrderCode,
                childOrderCode,
                """
                        {"ticketCode":"TKT202606220001-LINE-1-1","voucherCode":"TKT202606220001-LINE-1-1","qrCodePayload":"TKT202606220001-LINE-1-1","fields":{"orderCode":"TKT202606220001","subOrderCode":"TKT202606220001-LINE-1-1","ticketCode":"TKT202606220001-LINE-1-1","voucherCode":"TKT202606220001-LINE-1-1","qrCodePayload":"TKT202606220001-LINE-1-1","codeImage":"LOCAL_GENERATED_IMAGE"}}
                        """,
                null
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(zhiyoubaoTicketItem()));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(fulfillment));
        when(thirdPartyService.queryZhiyoubaoCodeImage("TKT202606220001"))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "sendCodeImg",
                        "0",
                        "success",
                        "",
                        Map.of("img", "/9j/RUZHSA==")
                ));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers())
                .singleElement()
                .satisfies(voucher -> {
                    assertThat(voucher.get("ticketCode")).isEqualTo("");
                    assertThat(voucher.get("voucherCode")).isEqualTo("");
                    assertThat(voucher.get("qrCodePayload")).isEqualTo("");
                    assertThat(voucher.get("codeImage")).isEqualTo("data:image/jpeg;base64,/9j/RUZHSA==");
                    assertThat(voucher.get("qrImage")).isNull();
                    @SuppressWarnings("unchecked")
                    Map<String, String> rawFields = (Map<String, String>) voucher.get("rawFields");
                    assertThat(rawFields.get("img")).isEqualTo("/9j/RUZHSA==");
                    assertThat(rawFields)
                            .doesNotContainKeys("ticketCode", "voucherCode", "qrCodePayload", "codeImage");
                });
        verify(thirdPartyService).queryZhiyoubaoCodeImage("TKT202606220001");
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImage(childOrderCode);
    }

    @Test
    void detailShouldIgnoreFailedZhiyoubaoFulfillmentWhenOtherTicketVouchersAreAvailable() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 1, 19, 45, 54, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow fastPassItem = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "TICKET_FAST_PASS_SIGHTSEEING_TRAIN",
                "TICKET",
                "欢乐漂流快速通",
                "fastPass",
                "",
                4800L,
                1,
                4800L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"fastPass\",\"categorySection\":\"fastPass\"}"
        );
        OrderLifecycleMapper.OrderItemRow zhiyoubaoItem = new OrderLifecycleMapper.OrderItemRow(
                "LINE-2",
                "11156",
                "TICKET",
                "【夏日特辑】暑期夜公园畅玩（限购3张）",
                "ticket",
                "",
                9900L,
                1,
                9900L,
                "{\"visitDate\":\"2026-07-03\",\"zhiyoubaoGoodsCode\":\"PST20141126001196\"}"
        );
        OrderLifecycleMapper.FulfillmentRow fastPassFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-FAST-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "LOCAL_FAST_PASS_VOUCHER",
                "WAIT_USE",
                "LOCAL",
                "TK202607010001",
                "TK202607010001",
                "{\"fields\":{\"ticketCode\":\"TK202607010001\",\"voucherCode\":\"TK202607010001\",\"codeImage\":\"iVBORw0KGgo=\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow failedZhiyoubaoFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-FAILED-1",
                "TKT202606220001",
                "LINE-2",
                "TICKET",
                "TICKET_CODE",
                "FAILED",
                "ZHIYOUBAO",
                "TKT202606220001",
                "",
                "{\"code\":\"6\",\"fields\":{\"code\":\"6\",\"description\":\"下单失败：无销售码价格或价格已禁用\"},\"description\":\"下单失败：无销售码价格或价格已禁用\"}",
                "下单失败：无销售码价格或价格已禁用"
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(fastPassItem, zhiyoubaoItem));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(fastPassFulfillment, failedZhiyoubaoFulfillment));

        OrderView view = service.detail("external-user-1", "TKT202606220001");

        assertThat(view.ticketVouchers())
                .singleElement()
                .satisfies(voucher -> {
                    assertThat(voucher.get("ticketCode")).isEqualTo("TK202607010001");
                    assertThat(voucher.get("ticketStatus")).isEqualTo("WAIT_USE");
                });
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImage(any());
    }

    @Test
    void detailShouldStillRequireLocalFastPassFulfillment() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 25, 18, 44, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "FAST-001",
                "TICKET",
                "快速通",
                "fastPass",
                "",
                8800L,
                1,
                8800L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"fastPass\",\"categorySection\":\"fastPass\"}"
        );

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of());

        assertThatThrownBy(() -> service.detail("external-user-1", "TKT202606220001"))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ORDER_TICKET_VOUCHER_NOT_FOUND");
        verify(thirdPartyService, never()).queryZhiyoubaoCodeImage(any());
    }

    @Test
    void handlePaymentPaidShouldIgnoreRefundingOrder() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 6, 22, 10, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("REFUNDING", "PENDING", "PROCESSING", paidAt.plusHours(1));

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAYNO-1",
                "TKT202606220001",
                "WECHAT",
                "CHANNEL-TRADE-1",
                13600L,
                paidAt,
                Map.of()
        ));

        verify(lifecycleMapper, never()).updatePaid(any(), any(), any(), any());
        verify(lifecycleMapper, never()).updateInventoryLocks(any(), any(), any(), any());
    }

    @Test
    void handlePaymentPaidShouldAutoRefundMallOrderWhenShendaRejectsBill() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 1, 21, 10, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow paying = mallOrderRow("PAYING", "NONE", "NONE", paidAt.minusMinutes(1));
        OrderLifecycleMapper.OrderRow paid = mallOrderRow("PAID", "NONE", "NONE", paidAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "H5MALL_PRODUCT_11002067975",
                "MALL_SKU",
                "KU一拖三公仔伸缩充电线",
                "mall",
                "HKP",
                6900L,
                1,
                6900L,
                "{\"productCode\":\"H5MALL_CODE_11002067975\",\"skuId\":\"H5MALL_SKU_11002067975\",\"warehouseId\":\"parkStore\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("MAL202606220001")).thenReturn(paying, paid);
        when(lifecycleMapper.updatePaid(
                eq("MAL202606220001"),
                eq("PAY20260701211000TEST01"),
                eq("WECHAT"),
                eq(paidAt)
        )).thenReturn(1);
        when(lifecycleMapper.findOrderItems("MAL202606220001")).thenReturn(List.of(item));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "CONFIRMED")));
        when(thirdPartyService.uploadShendaBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of(
                "_ERROR_MESSAGE_", "未找到编码为：11002067975的商品"
        )));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR20260701211000TEST01",
                "refundStatus", "SUCCESS"
        )));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY20260701211000TEST01",
                "MAL202606220001",
                "WECHAT",
                "WX-MALL-SHENDA-REJECT",
                6800L,
                paidAt,
                Map.of()
        ));

        verify(lifecycleMapper).updateFulfillment(
                any(String.class),
                eq("FAILED"),
                eq("MAL202606220001"),
                eq(null),
                any(String.class),
                eq("未找到编码为：11002067975的商品")
        );
        verify(lifecycleMapper).insertRefund(
                any(String.class),
                eq("MAL202606220001"),
                eq("PAY202606220001"),
                eq("MALL"),
                eq(6800L),
                eq("PROCESSING"),
                eq("SHENDA_ORDER_UPLOAD_FAILED"),
                eq("[]"),
                any(String.class)
        );
        verify(payClient).refund(argThat(request ->
                "MAL202606220001".equals(request.get("orderNo"))
                        && "PAY202606220001".equals(request.get("payNo"))
                        && Long.valueOf(6800L).equals(request.get("amountCent"))
                        && "SHENDA_ORDER_UPLOAD_FAILED".equals(request.get("reason"))
        ));
        verify(lifecycleMapper).updateStatus(
                eq("MAL202606220001"),
                eq(List.of("PAID", "FULFILLING")),
                eq("REFUNDED"),
                eq("FAILED"),
                eq("REFUNDED"),
                eq(null)
        );
        verify(lifecycleMapper).insertStatusEvent(
                eq("MAL202606220001"),
                eq("AUTO_REFUND_AFTER_SHENDA_UPLOAD_FAILED"),
                eq("FULFILLING"),
                eq("REFUNDED"),
                eq("SYSTEM"),
                eq("order-service"),
                argThat(payload -> payload.contains("未找到编码为：11002067975的商品"))
        );
        ArgumentCaptor<ShendaBillUploadRequest> shendaRequestCaptor = ArgumentCaptor.forClass(ShendaBillUploadRequest.class);
        verify(thirdPartyService, times(2)).uploadShendaBill(shendaRequestCaptor.capture());
        assertThat(shendaRequestCaptor.getAllValues().get(0).goodsInfo())
                .singleElement()
                .satisfies(line -> assertThat(line.get("goodscode")).isEqualTo("11002067975"));
    }

    @Test
    void handlePaymentPaidShouldIncludeNetFreightInShendaGoodsPaySum() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 24, 9, 28, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow paying = mallOrderWithFreightRow(
                "PAYING", "NONE", "NONE", paidAt.minusMinutes(1),
                7900L, 1000L, 158L, 0L, 8742L
        );
        OrderLifecycleMapper.OrderRow paid = mallOrderWithFreightRow(
                "PAID", "NONE", "NONE", paidAt,
                7900L, 1000L, 158L, 0L, 8742L
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "H5MALL_PRODUCT_10707067103",
                "H5MALL_SKU_10707067103",
                "测试商品",
                "mall",
                "HKP",
                7900L,
                1,
                7900L,
                "{\"productCode\":\"H5MALL_CODE_10707067103\",\"skuId\":\"H5MALL_SKU_10707067103\",\"warehouseId\":\"parkStore\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("MAL202606220001")).thenReturn(paying, paid);
        when(lifecycleMapper.updatePaid(
                eq("MAL202606220001"),
                eq("PAY20260724092800FREIGHT"),
                eq("WECHAT"),
                eq(paidAt)
        )).thenReturn(1);
        when(lifecycleMapper.findOrderItems("MAL202606220001")).thenReturn(List.of(item));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "CONFIRMED")));
        when(thirdPartyService.uploadShendaBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of(
                "success", "true"
        )));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY20260724092800FREIGHT",
                "MAL202606220001",
                "WECHAT",
                "WX-MALL-FREIGHT",
                8742L,
                paidAt,
                Map.of()
        ));

        ArgumentCaptor<ShendaBillUploadRequest> shendaRequestCaptor = ArgumentCaptor.forClass(ShendaBillUploadRequest.class);
        verify(thirdPartyService).uploadShendaBill(shendaRequestCaptor.capture());
        ShendaBillUploadRequest request = shendaRequestCaptor.getValue();
        assertThat(request.payInfo()).singleElement().satisfies(pay ->
                assertThat(pay.get("PaySum")).isEqualTo("87.42")
        );
        assertThat(request.goodsInfo()).singleElement().satisfies(product -> {
            assertThat(product.get("goodscode")).isEqualTo("10707067103");
            assertThat(product.get("goodsname")).isEqualTo("测试商品");
            assertThat(product.get("PaySum")).isEqualTo("89.00");
            assertThat(product.get("freight")).isEqualTo("10.00");
            assertThat(product.get("rebate")).isEqualTo(new java.math.BigDecimal("1.58"));
        });
    }

    @Test
    void handlePaymentPaidShouldUploadFreightAsSeparateShendaGoodsWhenConfigured() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = new UnifiedOrderService(
                mock(OrderCatalogMapper.class),
                lifecycleMapper,
                promotionClient,
                payClient,
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK",
                "HKP_MALL_FREIGHT",
                DEFAULT_TEST_CLOCK
        );
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 24, 9, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow paying = mallOrderWithFreightRow(
                "PAYING", "NONE", "NONE", paidAt.minusMinutes(1),
                7900L, 1000L, 158L, 0L, 8742L
        );
        OrderLifecycleMapper.OrderRow paid = mallOrderWithFreightRow(
                "PAID", "NONE", "NONE", paidAt,
                7900L, 1000L, 158L, 0L, 8742L
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "H5MALL_PRODUCT_10707067103",
                "H5MALL_SKU_10707067103",
                "测试商品",
                "mall",
                "HKP",
                7900L,
                1,
                7900L,
                "{\"productCode\":\"H5MALL_CODE_10707067103\",\"skuId\":\"H5MALL_SKU_10707067103\",\"warehouseId\":\"parkStore\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("MAL202606220001")).thenReturn(paying, paid);
        when(lifecycleMapper.updatePaid(any(), any(), any(), any())).thenReturn(1);
        when(lifecycleMapper.findOrderItems("MAL202606220001")).thenReturn(List.of(item));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "CONFIRMED")));
        when(thirdPartyService.uploadShendaBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of(
                "success", "true"
        )));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY20260724093000FREIGHT",
                "MAL202606220001",
                "WECHAT",
                "WX-MALL-FREIGHT-LINE",
                8742L,
                paidAt,
                Map.of()
        ));

        ArgumentCaptor<ShendaBillUploadRequest> shendaRequestCaptor = ArgumentCaptor.forClass(ShendaBillUploadRequest.class);
        verify(thirdPartyService).uploadShendaBill(shendaRequestCaptor.capture());
        assertThat(shendaRequestCaptor.getValue().goodsInfo()).singleElement().satisfies(product -> {
            assertThat(product.get("goodscode")).isEqualTo("10707067103");
            assertThat(product.get("PaySum")).isEqualTo("89.00");
            assertThat(product.get("freight")).isEqualTo("10.00");
        });
    }

    @Test
    void handlePaymentPaidShouldIncreaseMallProductSalesAfterMallOrderPaid() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 14, 12, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow paying = mallOrderRow("PAYING", "NONE", "NONE", paidAt.minusMinutes(1));
        OrderLifecycleMapper.OrderRow paid = mallOrderRow("PAID", "NONE", "NONE", paidAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "H5MALL_PRODUCT_11002067975",
                "H5MALL_SKU_11002067975",
                "KU一拖三公仔伸缩充电线",
                "mall",
                "HKP",
                6900L,
                2,
                13800L,
                "{\"productCode\":\"H5MALL_CODE_11002067975\",\"skuId\":\"H5MALL_SKU_11002067975\",\"warehouseId\":\"parkStore\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("MAL202606220001")).thenReturn(paying, paid);
        when(lifecycleMapper.updatePaid(
                eq("MAL202606220001"),
                eq("PAY20260714120000MALL01"),
                eq("WECHAT"),
                eq(paidAt)
        )).thenReturn(1);
        when(lifecycleMapper.findOrderItems("MAL202606220001")).thenReturn(List.of(item));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "CONFIRMED")));
        when(thirdPartyService.uploadShendaBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of(
                "success", "true"
        )));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY20260714120000MALL01",
                "MAL202606220001",
                "WECHAT",
                "WX-MALL-SALES-INCREASE",
                6800L,
                paidAt,
                Map.of()
        ));

        verify(catalogMapper).increaseMallProductSales("11002067975", 2);
    }

    @Test
    void handlePaymentPaidShouldFulfillHotelWithoutShendaBillUpload() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 1, 22, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow paying = hotelOrderRow("PAYING", "NONE", "NONE", paidAt.minusMinutes(1));
        OrderLifecycleMapper.OrderRow paid = hotelOrderRow("PAID", "NONE", "NONE", paidAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-HOTEL-1",
                "HKP-HOTEL-001",
                "HOTEL_ROOM",
                "Hello Kitty Park 主题度假酒店",
                "ROOM-KITTY",
                "HKP",
                100L,
                1,
                100L,
                "{\"hotelId\":\"HKP-HOTEL-001\",\"roomTypeId\":\"ROOM-KITTY\",\"ratePlanId\":\"RP-1\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("HTL202606220001")).thenReturn(paying, paid);
        when(lifecycleMapper.updatePaid(
                eq("HTL202606220001"),
                eq("PAY20260701223000TEST01"),
                eq("WECHAT"),
                eq(paidAt)
        )).thenReturn(1);
        when(lifecycleMapper.findOrderItems("HTL202606220001")).thenReturn(List.of(item));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of("status", "CONFIRMED")));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY20260701223000TEST01",
                "HTL202606220001",
                "WECHAT",
                "WX-HOTEL-PAID",
                100L,
                paidAt,
                Map.of()
        ));

        verify(lifecycleMapper).insertFulfillment(
                any(String.class),
                eq("HTL202606220001"),
                eq(null),
                eq("HOTEL"),
                eq("HOTEL_BOOKING"),
                eq("SUCCESS"),
                eq("INTERNAL"),
                eq("HTL202606220001"),
                eq("HTL202606220001"),
                any(String.class),
                eq(null)
        );
        verify(lifecycleMapper).updateStatus(
                eq("HTL202606220001"),
                eq(List.of("PAID")),
                eq("WAIT_USE"),
                eq("WAIT_USE"),
                eq(null),
                eq(null)
        );
        verify(thirdPartyService, never()).uploadShendaBill(any());
    }

    @Test
    void refundShouldNotUploadShendaBillForHotelOrder() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 1, 22, 45, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = hotelOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-HOTEL-1",
                "HKP-HOTEL-001",
                "HOTEL_ROOM",
                "Hello Kitty Park 主题度假酒店",
                "ROOM-KITTY",
                "HKP",
                100L,
                1,
                100L,
                "{\"hotelId\":\"HKP-HOTEL-001\",\"roomTypeId\":\"ROOM-KITTY\",\"ratePlanId\":\"RP-1\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("HTL202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("HTL202606220001")).thenReturn(List.of(item));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR20260701224500HOTEL01",
                "status", "SUCCESS"
        )));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "HTL202606220001",
                new OrderRefundRequest(null, List.of(), "酒店订单退款")
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(thirdPartyService, never()).uploadShendaBill(any());
        verify(lifecycleMapper).updateRefund(
                any(String.class),
                eq("SUCCESS"),
                eq("PFR20260701224500HOTEL01"),
                any(String.class),
                eq(null)
        );
    }

    @Test
    void refundShouldDecreaseMallProductSalesWhenFullRefundSucceeded() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 14, 12, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = mallOrderRow("FULFILLING", "PROCESSING", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "H5MALL_PRODUCT_9080050461",
                "H5MALL_SKU_9080050461",
                "熊本熊PU钥匙扣",
                "mall",
                "HKP",
                3900L,
                2,
                7800L,
                "{\"productCode\":\"H5MALL_CODE_9080050461\",\"skuId\":\"H5MALL_SKU_9080050461\",\"warehouseId\":\"parkStore\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("MAL202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("MAL202606220001")).thenReturn(List.of(item));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR20260714123000MALL01",
                "refundStatus", "SUCCESS"
        )));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));
        when(thirdPartyService.uploadShendaBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of(
                "success", "true"
        )));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "MAL202606220001",
                new OrderRefundRequest(null, List.of(), "商城全额退款")
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(catalogMapper).decreaseMallProductSales("9080050461", 2);
    }

    @Test
    void refundShouldUploadOfflinePosStoreAndCouponPaymentSplitToShenda() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 8, 8, 10, 31, 37, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "WXS_DN0021_20260808090449_5",
                "openid-pos",
                "WECHAT_MINI_PROGRAM",
                "wx-app",
                "openid-pos",
                "MALL",
                "FULFILLED",
                "POS",
                "OFFLINE",
                "L1",
                20700L,
                0L,
                914L,
                0L,
                19786L,
                "QUOTE-POS-1",
                "PROMO-POS-1",
                "[\"COUPON-POS-5\"]",
                "BYPASSPOSWXS_DN0021_20260808090449_5",
                "FULFILLED",
                "NONE",
                "微信用户",
                "15200000000",
                null,
                "{\"source\":\"POS_LEGACY_MOBILEAPI\",\"storeId\":\"001020\","
                        + "\"storeType\":\"retail\",\"checkOutPaymentId\":\"CASH\"}",
                paidAt,
                paidAt,
                paidAt
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "10904070215",
                "SKU",
                "花车系列盲盒组合冰箱贴",
                "retail",
                "HKP",
                6900L,
                3,
                20286L,
                "{\"shendaRowNo\":\"1\"}"
        );
        when(lifecycleMapper.findOrderForUpdate(row.orderNo())).thenReturn(row);
        when(lifecycleMapper.findOrderItems(row.orderNo())).thenReturn(List.of(item));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of(
                "returnedCount", 1,
                "returnedCouponNos", List.of("COUPON-POS-5")
        )));
        when(thirdPartyService.uploadShendaBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of(
                "errCode", "0",
                "msg", "请求成功"
        )));

        OrderOperationResponse response = service.refund(
                "openid-pos",
                row.orderNo(),
                new OrderRefundRequest(null, List.of(), "线下 POS 退款")
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        ArgumentCaptor<ShendaBillUploadRequest> requestCaptor =
                ArgumentCaptor.forClass(ShendaBillUploadRequest.class);
        verify(thirdPartyService).uploadShendaBill(requestCaptor.capture());
        ShendaBillUploadRequest request = requestCaptor.getValue();
        assertThat(request.locationCode()).isEqualTo("001020");
        assertThat(request.storageCode()).isEqualTo("001020");
        assertThat(request.goodsInfo()).singleElement().satisfies(goods -> {
            assertThat(goods.get("GoodsCount")).isEqualTo(-3L);
            assertThat(goods.get("PaySum")).isEqualTo("-202.86");
            assertThat(goods.get("rebate")).isEqualTo(new BigDecimal("-4.14"));
        });
        assertThat(request.payInfo()).containsExactly(
                Map.of("PayTypeCode", "98", "PaySum", "-197.86"),
                Map.of("PayTypeCode", "25", "PaySum", "-5.00")
        );
        verify(payClient, never()).refund(any());
    }

    @Test
    void refundShouldNotDecreaseMallProductSalesWhenPartialRefundSucceeded() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 14, 12, 45, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = mallOrderRow("FULFILLING", "PROCESSING", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "H5MALL_PRODUCT_9080050461",
                "H5MALL_SKU_9080050461",
                "熊本熊PU钥匙扣",
                "mall",
                "HKP",
                3900L,
                2,
                7800L,
                "{\"productCode\":\"H5MALL_CODE_9080050461\",\"skuId\":\"H5MALL_SKU_9080050461\",\"warehouseId\":\"parkStore\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("MAL202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("MAL202606220001")).thenReturn(List.of(item));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR20260714124500MALL01",
                "refundStatus", "SUCCESS"
        )));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));
        when(thirdPartyService.uploadShendaBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of(
                "success", "true"
        )));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "MAL202606220001",
                new OrderRefundRequest(1000L, List.of(), "商城部分退款")
        );

        assertThat(response.status()).isEqualTo("PART_REFUNDED");
        verify(catalogMapper, never()).decreaseMallProductSales(any(String.class), anyInt());
    }

    @Test
    void refundShouldAllowCompletedMallOrderFromAdminAftersale() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 9, 18, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = mallOrderRow("COMPLETED", "FULFILLED", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "H5MALL_PRODUCT_9080050461",
                "H5MALL_SKU_9080050461",
                "熊本熊PU钥匙扣",
                "mall",
                "HKP",
                8580L,
                2,
                17160L,
                "{\"productCode\":\"H5MALL_CODE_9080050461\",\"skuId\":\"H5MALL_SKU_9080050461\",\"warehouseId\":\"parkStore\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("MAL202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("MAL202606220001")).thenReturn(List.of(item));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR20260709184000MALL01",
                "refundStatus", "SUCCESS"
        )));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));
        when(thirdPartyService.uploadShendaBill(any())).thenReturn(new ShendaMobileApiResponse(Map.of(
                "success", "true"
        )));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "MAL202606220001",
                new OrderRefundRequest(null, List.of(), "后台售后审核退款"),
                "ADMIN",
                "admin-config"
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(payClient).refund(any());
        verify(lifecycleMapper).updateStatus(
                eq("MAL202606220001"),
                eq(List.of("COMPLETED")),
                eq("REFUNDED"),
                eq(null),
                eq("REFUNDED"),
                eq(null)
        );
    }

    @Test
    void refundShouldSkipPaymentWhenLegacyImportedOrderHasNoPayNo() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, mock(OrderThirdPartyService.class));
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 8, 6, 13, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "CB20260701158966",
                "LP00412347",
                "WECHAT",
                "LEGACY_IMPORT",
                "LEGACY:LP00412347",
                "HOTEL",
                "FULFILLED",
                "WECHAT",
                "WECHAT",
                "L1",
                123405L,
                0L,
                0L,
                0L,
                123405L,
                null,
                null,
                "[]",
                null,
                "FULFILLED",
                "NONE",
                "微信用户",
                "13569503672",
                "老系统消费记录导入",
                "{\"legacyImported\":true,\"legacyOrderNo\":\"CB20260701158966\",\"sourceFile\":\"消费记录.xlsx\"}",
                updatedAt,
                updatedAt.minusDays(30),
                updatedAt
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "CB20260701158966_ITEM_1",
                "HOTEL_ROOM",
                "安吉银润锦江城堡酒店",
                "legacy_hotel",
                "LEGACY_IMPORT",
                123405L,
                1,
                123405L,
                "{\"legacyImported\":true}"
        );
        when(lifecycleMapper.findOrderForUpdate("CB20260701158966")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("CB20260701158966")).thenReturn(List.of(item));
        when(lifecycleMapper.findLinkedChildOrderForUpdate("CB20260701158966", "TICKET")).thenReturn(null);
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));

        OrderOperationResponse response = service.refund(
                "LP00412347",
                "CB20260701158966",
                new OrderRefundRequest(123405L, List.of(), "同意退款"),
                "ADMIN",
                "admin-config"
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(payClient, never()).refund(any());
        verify(lifecycleMapper).insertRefund(
                any(String.class),
                eq("CB20260701158966"),
                isNull(),
                eq("HOTEL"),
                eq(123405L),
                eq("PROCESSING"),
                eq("同意退款"),
                any(String.class),
                any(String.class)
        );
        verify(lifecycleMapper).updateRefund(
                any(String.class),
                eq("SUCCESS"),
                any(),
                any(String.class),
                isNull()
        );
    }

    @Test
    void refundShouldRejectCompletedMallOrderForUserRequest() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 9, 18, 45, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = mallOrderRow("COMPLETED", "FULFILLED", "NONE", updatedAt);

        when(lifecycleMapper.findOrderForUpdate("MAL202606220001")).thenReturn(row);

        assertThatThrownBy(() -> service.refund(
                "external-user-1",
                "MAL202606220001",
                new OrderRefundRequest(null, List.of(), "用户直接退款")
        ))
                .isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("ORDER_REFUND_NOT_ALLOWED");

        verify(lifecycleMapper, never()).findOrderItems(any(String.class));
    }

    @Test
    void statusSnapshotShouldSyncProcessingRefundWhenPayRefundSucceeded() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        OrderRefundPublisher refundPublisher = mock(OrderRefundPublisher.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        service.setOrderRefundPublisher(refundPublisher);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 26, 1, 15, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow processing = ticketOrderRow("REFUNDING", "PENDING", "PROCESSING", updatedAt);
        OrderLifecycleMapper.OrderRow refunded = ticketOrderRow("REFUNDED", "REFUNDED", "REFUNDED", updatedAt.plusMinutes(1));

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001"))
                .thenReturn(processing)
                .thenReturn(refunded);
        when(lifecycleMapper.findLatestRefund("TKT202606220001")).thenReturn(new OrderLifecycleMapper.RefundRow(
                "RF20260626011508CCEE1FA8",
                "PROCESSING",
                13600L,
                "用户申请退款",
                null,
                "{\"vendor\":\"ZHIYOUBAO\",\"status\":\"SUCCESS\"}"
        ));
        when(payClient.queryRefund("RF20260626011508CCEE1FA8")).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR20260626011509ABCDEF01",
                "refundStatus", "SUCCESS"
        )));
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of());
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of());
        when(lifecycleMapper.findTicketInstancesByOrderNo("TKT202606220001")).thenReturn(List.of());
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));

        OrderStatusSnapshotView snapshot = service.statusSnapshot("external-user-1", "TKT202606220001");

        assertThat(snapshot.orderStatus()).isEqualTo("REFUNDED");
        assertThat(snapshot.paymentStatus()).isEqualTo("refunded");
        assertThat(snapshot.refundStatus()).isEqualTo("REFUNDED");
        verify(payClient).queryRefund("RF20260626011508CCEE1FA8");
        verify(lifecycleMapper).updateRefund(
                eq("RF20260626011508CCEE1FA8"),
                eq("SUCCESS"),
                eq("PFR20260626011509ABCDEF01"),
                any(String.class),
                eq(null)
        );
        verify(lifecycleMapper).updateStatus(
                eq("TKT202606220001"),
                argThat(statuses -> statuses.contains("REFUNDING") && statuses.contains("FULFILLING")),
                eq("REFUNDED"),
                eq("REFUNDED"),
                eq("REFUNDED"),
                eq(null)
        );
    }

    @Test
    void statusSnapshotShouldSyncProcessingRefundWithRefundingAllowedWhenLoadedOrderStatusIsStale() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, mock(OrderThirdPartyService.class));
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 1, 22, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow stale = ticketOrderRow("FULFILLING", "FAILED", "PROCESSING", updatedAt);
        OrderLifecycleMapper.OrderRow refunded = ticketOrderRow("REFUNDED", "REFUNDED", "REFUNDED", updatedAt.plusMinutes(1));

        when(lifecycleMapper.findOrder("external-user-1", "TKT202606220001"))
                .thenReturn(stale)
                .thenReturn(refunded);
        when(lifecycleMapper.findLatestRefund("TKT202606220001")).thenReturn(new OrderLifecycleMapper.RefundRow(
                "RF2026070121591298885222W",
                "PROCESSING",
                13600L,
                "SHENDA_ORDER_UPLOAD_FAILED",
                null,
                "{}"
        ));
        when(payClient.queryRefund("RF2026070121591298885222W")).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR202607012159137CEC9EB61D0B",
                "refundStatus", "SUCCESS"
        )));
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of());
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of());
        when(lifecycleMapper.findTicketInstancesByOrderNo("TKT202606220001")).thenReturn(List.of());
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 1)));

        OrderStatusSnapshotView snapshot = service.statusSnapshot("external-user-1", "TKT202606220001");

        assertThat(snapshot.orderStatus()).isEqualTo("REFUNDED");
        verify(lifecycleMapper).updateStatus(
                eq("TKT202606220001"),
                argThat(statuses -> statuses.contains("FULFILLING") && statuses.contains("REFUNDING")),
                eq("REFUNDED"),
                eq("REFUNDED"),
                eq("REFUNDED"),
                eq(null)
        );
    }

    @Test
    void handlePaymentPaidShouldRecoverClosedOrderWhenPaidBeforeClose() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime closedAt = OffsetDateTime.of(2026, 6, 22, 10, 30, 0, 0, ZoneOffset.ofHours(8));
        OffsetDateTime paidAt = closedAt.minusMinutes(20);
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("CLOSED", "PENDING", "NONE", closedAt);

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.updatePaid("TKT202606220001", "PAYNO-1", "WECHAT", paidAt)).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of());

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAYNO-1",
                "TKT202606220001",
                "WECHAT",
                "CHANNEL-TRADE-1",
                13600L,
                paidAt,
                Map.of()
        ));

        verify(lifecycleMapper).updatePaid("TKT202606220001", "PAYNO-1", "WECHAT", paidAt);
        verify(lifecycleMapper).updateInventoryLocks(
                eq("TKT202606220001"),
                eq(List.of("LOCKED")),
                eq("CONFIRMED"),
                eq("PAYMENT_PAID")
        );
        verify(lifecycleMapper).insertStatusEvent(
                eq("TKT202606220001"),
                eq("PAYMENT_PAID"),
                eq("CLOSED"),
                eq("PAID"),
                eq("SYSTEM"),
                eq("pay-service"),
                any(String.class)
        );
    }

    @Test
    void handlePaymentPaidShouldContinueWhenPromotionSnapshotAlreadyUsed() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, mock(OrderThirdPartyService.class));
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 8, 19, 17, 15, 10, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT20260819171440561S7222V",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "PAYING",
                "WECHAT",
                "WECHAT",
                "L3",
                1L,
                0L,
                0L,
                0L,
                1L,
                "7260819162080538",
                "7260819162080595",
                "[]",
                "PAY20260819171451dbdb2db824fd",
                "NOT_STARTED",
                "NONE",
                "张三",
                "13800000000",
                "",
                "{\"idCard\":\"310123199001015678\"}",
                paidAt.minusMinutes(1),
                paidAt.minusMinutes(1),
                paidAt.minusMinutes(1)
        );
        when(lifecycleMapper.findOrderForUpdate("TKT20260819171440561S7222V")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(
                "TKT20260819171440561S7222V",
                "PAY20260819171451dbdb2db824fd",
                "WECHAT",
                paidAt
        )).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT20260819171440561S7222V")).thenReturn(List.of());
        when(promotionClient.confirm(any())).thenThrow(new RuntimeException(
                "[400] during [POST] to [/api/promotion/confirm]: "
                        + "{\"success\":false,\"code\":\"PROMOTION_SNAPSHOT_NOT_LOCKED\",\"message\":\"促销快照不存在或未锁定\"}"
        ));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY20260819171451dbdb2db824fd",
                "TKT20260819171440561S7222V",
                "WECHAT",
                "CHANNEL-TRADE-1",
                1L,
                paidAt,
                Map.of()
        ));

        verify(lifecycleMapper).updatePaid(
                "TKT20260819171440561S7222V",
                "PAY20260819171451dbdb2db824fd",
                "WECHAT",
                paidAt
        );
        verify(lifecycleMapper).insertStatusEvent(
                eq("TKT20260819171440561S7222V"),
                eq("PAYMENT_PAID"),
                eq("PAYING"),
                eq("PAID"),
                eq("SYSTEM"),
                eq("pay-service"),
                any(String.class)
        );
    }

    @Test
    void handlePaymentPaidShouldInsertTicketInstanceForZhiyoubaoTicket() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 6, 22, 10, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAID", "FULFILLING", "NONE", paidAt.minusMinutes(5));
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "PROD-1",
                "TICKET",
                "乐园门票",
                "ticket",
                "brand",
                6800L,
                2,
                13600L,
                "{\"visitDate\":\"2026-06-30\",\"productCode\":\"PARK-TICKET\",\"skuId\":\"SKU-1\",\"skuName\":\"成人票\",\"zhiyoubaoGoodsCode\":\"ZTB-GOODS-1\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(eq("TKT202606220001"), eq("PAYNO-1"), eq("WECHAT"), eq(paidAt))).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", "TKT202606220001")
        ));
        when(thirdPartyService.sendZhiyoubaoSms("TKT202606220001", null))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "sendSms",
                        "0",
                        "success",
                        "",
                        Map.of("orderCode", "TKT202606220001")
                ));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAYNO-1",
                "TKT202606220001",
                "WECHAT",
                "CHANNEL-TRADE-1",
                13600L,
                paidAt,
                Map.of()
        ));

        verify(thirdPartyService).sendZhiyoubaoCode(argThat(request ->
                request.ticketOrders().size() == 1
                        && request.ticketOrders().get(0).quantity() == 2
                        && request.ticketOrders().get(0).orderCode().equals("TKT202606220001-LINE-1")
                        && request.ticketOrders().get(0).totalPrice().compareTo(new BigDecimal("136.00")) == 0
                        && (request.ticketOrders().get(0).credentials() == null
                        || request.ticketOrders().get(0).credentials().isEmpty())
        ));
        verify(thirdPartyService).sendZhiyoubaoSms("TKT202606220001", null);
        verify(lifecycleMapper).insertTicketInstance(
                eq("TKT202606220001-LINE-1-1"),
                eq("TKT202606220001"),
                eq("LINE-1"),
                eq("PROD-1"),
                eq("PARK-TICKET"),
                eq("乐园门票"),
                eq("SKU-1"),
                eq("成人票"),
                eq(""),
                eq("张*"),
                eq("张*"),
                eq("138****0000"),
                eq("3101********5678"),
                any(String.class),
                eq(java.time.LocalDate.of(2026, 6, 30)),
                any(),
                any(),
                eq("unused"),
                eq("TKT202606220001-LINE-1-1"),
                eq(1),
                eq(1),
                eq(0),
                eq("none"),
                eq("wechat"),
                eq(""),
                any(),
                any(String.class),
                eq("order-service")
        );
        verify(lifecycleMapper).insertTicketInstanceOperationLog(
                any(String.class),
                eq("TKT202606220001-LINE-1-1"),
                eq("TKT202606220001"),
                eq("issue"),
                eq("success"),
                eq("thirdparty"),
                eq("zhiyoubao"),
                eq(""),
                eq(null),
                eq("unused"),
                eq("ZHIYOUBAO_ISSUE"),
                any(String.class),
                any(String.class),
                any(String.class),
                any()
        );
        verify(lifecycleMapper).insertTicketInstance(
                eq("TKT202606220001-LINE-1-2"),
                eq("TKT202606220001"),
                eq("LINE-1"),
                eq("PROD-1"),
                eq("PARK-TICKET"),
                eq("乐园门票"),
                eq("SKU-1"),
                eq("成人票"),
                eq(""),
                eq("张*"),
                eq("张*"),
                eq("138****0000"),
                eq("3101********5678"),
                any(String.class),
                eq(java.time.LocalDate.of(2026, 6, 30)),
                any(),
                any(),
                eq("unused"),
                eq("TKT202606220001-LINE-1-2"),
                eq(1),
                eq(1),
                eq(0),
                eq("none"),
                eq("wechat"),
                eq(""),
                any(),
                any(String.class),
                eq("order-service")
        );
        verify(lifecycleMapper, times(2)).insertTicketInstanceOperationLog(
                any(String.class),
                any(String.class),
                eq("TKT202606220001"),
                eq("issue"),
                eq("success"),
                eq("thirdparty"),
                eq("zhiyoubao"),
                eq(""),
                eq(null),
                eq("unused"),
                eq("ZHIYOUBAO_ISSUE"),
                any(String.class),
                any(String.class),
                any(String.class),
                any()
        );
    }

    @Test
    void handlePaymentPaidShouldKeepPurchaseQuantityForComboWithoutPersonAmplify() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 20, 10, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAID", "FULFILLING", "NONE", paidAt.minusMinutes(5));
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-SUMMER-FAM-SAME",
                "TICKET",
                "暑期家庭票(当日)",
                "combo",
                "brand",
                13600L,
                1,
                13600L,
                "{\"visitDate\":\"2026-07-20\",\"productCode\":\"HKP-PKG-SUMMER-FAM-SAME\",\"productType\":\"combo\",\"dayMode\":\"sameDay\",\"packagePersonCount\":\"3\",\"packageComposition\":\"成人×2,儿童×1\",\"zhiyoubaoGoodsCode\":\"PST20240911970231\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(eq("TKT202606220001"), eq("PAYNO-1"), eq("WECHAT"), eq(paidAt))).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", "TKT202606220001")
        ));
        when(thirdPartyService.sendZhiyoubaoSms("TKT202606220001", null))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "sendSms",
                        "0",
                        "success",
                        "",
                        Map.of("orderCode", "TKT202606220001")
                ));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAYNO-1",
                "TKT202606220001",
                "WECHAT",
                "CHANNEL-TRADE-1",
                13600L,
                paidAt,
                Map.of()
        ));

        // 买 1 份家庭套餐不再按人数放大，智游宝 quantity=1，totalPrice 保持订单行应付 136.00。
        verify(thirdPartyService).sendZhiyoubaoCode(argThat(request ->
                request.ticketOrders().size() == 1
                        && request.ticketOrders().get(0).quantity() == 1
                        && request.ticketOrders().get(0).totalPrice().compareTo(new BigDecimal("136.00")) == 0
                        && "PST20240911970231".equals(request.ticketOrders().get(0).goodsCode())
        ));
        verify(lifecycleMapper, times(1)).insertFulfillment(
                any(String.class),
                eq("TKT202606220001"),
                eq("LINE-1"),
                eq("TICKET"),
                eq("TICKET_CODE"),
                eq("PROCESSING"),
                eq("ZHIYOUBAO"),
                eq("TKT202606220001-LINE-1"),
                eq(null),
                any(String.class),
                eq(null)
        );
    }

    @Test
    void handlePaymentPaidShouldPassCredentialsForComboPackageOnly() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 21, 11, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAID", "FULFILLING", "NONE", paidAt.minusMinutes(5));
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-SUMMER-FAM-SAME",
                "TICKET",
                "当日暑期家庭票(1日升级2日)",
                "combo",
                "brand",
                13600L,
                1,
                13600L,
                "{\"visitDate\":\"2026-07-21\",\"productType\":\"combo\",\"zhiyoubaoGoodsCode\":\"PFT202605201166740\",\"travelers\":[{\"name\":\"李四\",\"idCard\":\"310101199203034321\"}]}"
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(eq("TKT202606220001"), eq("PAYNO-1"), eq("WECHAT"), eq(paidAt))).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", "TKT202606220001")
        ));
        when(thirdPartyService.sendZhiyoubaoSms("TKT202606220001", null))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "sendSms",
                        "0",
                        "success",
                        "",
                        Map.of("orderCode", "TKT202606220001")
                ));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAYNO-1",
                "TKT202606220001",
                "WECHAT",
                "CHANNEL-TRADE-1",
                13600L,
                paidAt,
                Map.of()
        ));

        verify(thirdPartyService).sendZhiyoubaoCode(argThat(request ->
                request.ticketOrders().size() == 1
                        && "PFT202605201166740".equals(request.ticketOrders().get(0).goodsCode())
                        && request.ticketOrders().get(0).credentials() != null
                        && request.ticketOrders().get(0).credentials().size() == 1
                        && "李四".equals(request.ticketOrders().get(0).credentials().get(0).name())
                        && "id".equals(request.ticketOrders().get(0).credentials().get(0).idType())
                        && "310101199203034321".equals(request.ticketOrders().get(0).credentials().get(0).id())
        ));
    }

    @Test
    void fulfillTicketShouldIssuePackageTicketsWithAdultAndChildProductionCodes() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = new UnifiedOrderService(
                catalogMapper,
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderPayClient.class),
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK"
        );
        LocalDate visitDate = LocalDate.parse("2026-08-21");
        when(catalogMapper.findTicketItem("10940", "10940_standard", visitDate))
                .thenReturn(packageTicketCatalogRow(
                        "10940",
                        "当日成人票（1日升级2日）",
                        29000L,
                        "PST202501171026761"
                ));
        when(catalogMapper.findTicketItem("10941", "10941_standard", visitDate))
                .thenReturn(packageTicketCatalogRow(
                        "10941",
                        "当日儿童票（1日升级2日）",
                        18000L,
                        "PST20241030992423"
                ));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAID", "FULFILLING", "NONE", OffsetDateTime.now());
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐1088元",
                "package",
                "brand",
                108800L,
                1,
                108800L,
                "{\"visitDate\":\"2026-08-21\",\"productType\":\"package\",\"productCode\":\"HKP-PKG-FAMILY-1088\","
                        + "\"travelers\":["
                        + "{\"name\":\"成人一\",\"idCard\":\"310101199001011234\",\"role\":\"adult\"},"
                        + "{\"name\":\"成人二\",\"idCard\":\"310101199002021234\",\"role\":\"adult\"},"
                        + "{\"name\":\"儿童一\",\"idCard\":\"310101201501011234\",\"role\":\"child\"}"
                        + "]}"
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", "TKT202606220001")
        ));
        when(thirdPartyService.sendZhiyoubaoSms("TKT202606220001", null))
                .thenReturn(new ZhiyoubaoGatewayResponse("sendSms", "0", "success", "", Map.of()));

        service.fulfillPaidOrder("TKT202606220001", "TICKET");

        verify(thirdPartyService).sendZhiyoubaoCode(argThat(request ->
                request.ticketOrders().size() == 3
                        && request.ticketOrders().stream().filter(order -> "PST202606241171824".equals(order.goodsCode())
                                && "会员1088套餐成人票".equals(order.goodsName())
                                && new BigDecimal("150.00").compareTo(order.price()) == 0).count() == 2
                        && request.ticketOrders().stream().filter(order -> "PST202606241171826".equals(order.goodsCode())
                                && "会员1088套餐儿童票".equals(order.goodsName())
                                && new BigDecimal("100.00").compareTo(order.price()) == 0).count() == 1
                        && request.ticketOrders().stream().allMatch(order ->
                                order.credentials() == null || order.credentials().isEmpty())
        ));
    }

    @Test
    void fulfillTicketShouldIssuePackageTicketsWithSameDayProductionCodesWhenVisitDateIsToday() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = new UnifiedOrderService(
                catalogMapper,
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderPayClient.class),
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK"
        );
        LocalDate visitDate = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        when(catalogMapper.findTicketItem("10943", "10943_standard", visitDate))
                .thenReturn(packageTicketCatalogRow(
                        "10943",
                        "当日成人票（1日升级2日）",
                        29000L,
                        "PST202607091174328"
                ));
        when(catalogMapper.findTicketItem("10944", "10944_standard", visitDate))
                .thenReturn(packageTicketCatalogRow(
                        "10944",
                        "当日儿童票（1日升级2日）",
                        18000L,
                        "PST202607091174329"
                ));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAID", "FULFILLING", "NONE", OffsetDateTime.now());
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐1088元",
                "package",
                "brand",
                108800L,
                1,
                108800L,
                "{\"visitDate\":\"" + visitDate + "\",\"productType\":\"package\",\"productCode\":\"HKP-PKG-FAMILY-1088\","
                        + "\"travelers\":["
                        + "{\"name\":\"成人一\",\"idCard\":\"310101199001011234\",\"role\":\"adult\"},"
                        + "{\"name\":\"成人二\",\"idCard\":\"310101199002021234\",\"role\":\"adult\"},"
                        + "{\"name\":\"儿童一\",\"idCard\":\"310101201501011234\",\"role\":\"child\"}"
                        + "]}"
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", "TKT202606220001")
        ));
        when(thirdPartyService.sendZhiyoubaoSms("TKT202606220001", null))
                .thenReturn(new ZhiyoubaoGatewayResponse("sendSms", "0", "success", "", Map.of()));

        service.fulfillPaidOrder("TKT202606220001", "TICKET");

        verify(thirdPartyService).sendZhiyoubaoCode(argThat(request ->
                request.ticketOrders().size() == 3
                        && request.ticketOrders().stream().filter(order -> "PST202606241171824".equals(order.goodsCode())
                                && new BigDecimal("150.00").compareTo(order.price()) == 0).count() == 2
                        && request.ticketOrders().stream().filter(order -> "PST202606241171826".equals(order.goodsCode())
                                && new BigDecimal("100.00").compareTo(order.price()) == 0).count() == 1
        ));
    }

    @Test
    void fulfillTicketShouldIssueThreeTicketsFromPackageAudienceWhenOnlyOneTravelerSubmitted() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        PackageOrderFulfillmentService packageOrderFulfillmentService = mock(PackageOrderFulfillmentService.class);
        UnifiedOrderService service = new UnifiedOrderService(
                catalogMapper,
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderPayClient.class),
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK"
        );
        service.setPackageOrderFulfillmentService(packageOrderFulfillmentService);
        LocalDate visitDate = LocalDate.parse("2026-08-25");
        when(catalogMapper.findTicketItem("10940", "10940_standard", visitDate))
                .thenReturn(packageTicketCatalogRow(
                        "10940",
                        "当日成人票（1日升级2日）",
                        29000L,
                        "PST202501171026761"
                ));
        when(catalogMapper.findTicketItem("10941", "10941_standard", visitDate))
                .thenReturn(packageTicketCatalogRow(
                        "10941",
                        "当日儿童票（1日升级2日）",
                        18000L,
                        "PST20241030992423"
                ));
        when(packageOrderFulfillmentService.findPackageProduct("TKT202606220001"))
                .thenReturn(familyPackageProductView());
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("TKT202606220001", "PAID", "FULFILLING", "NONE", OffsetDateTime.now());
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐1088元",
                "package",
                "brand",
                1L,
                1,
                1L,
                "{\"visitDate\":\"2026-08-25\",\"productType\":\"package\",\"productCode\":\"HKP-PKG-FAMILY-1088\","
                        + "\"packageComposition\":\"成人×1\",\"travelers\":["
                        + "{\"name\":\"张信云\",\"idCard\":\"341181198811295615\",\"role\":\"adult\"}"
                        + "]}"
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", "TKT202606220001")
        ));
        when(thirdPartyService.sendZhiyoubaoSms("TKT202606220001", null))
                .thenReturn(new ZhiyoubaoGatewayResponse("sendSms", "0", "success", "", Map.of()));

        service.fulfillPaidOrder("TKT202606220001", "TICKET");

        verify(thirdPartyService).sendZhiyoubaoCode(argThat(request ->
                request.ticketOrders().size() == 3
                        && request.ticketOrders().stream().filter(order -> "PST202606241171824".equals(order.goodsCode())).count() == 2
                        && request.ticketOrders().stream().filter(order -> "PST202606241171826".equals(order.goodsCode())).count() == 1
                        && request.ticketOrders().stream().allMatch(order ->
                                order.credentials() == null || order.credentials().isEmpty())
        ));
    }

    @Test
    void handlePaymentPaidShouldPassCredentialsForCrossScenePackage() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = new UnifiedOrderService(
                catalogMapper,
                lifecycleMapper,
                promotionClient,
                mock(OrderPayClient.class),
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK"
        );
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 8, 20, 12, 0, 0, 0, ZoneOffset.ofHours(8));
        LocalDate visitDate = LocalDate.parse("2026-08-21");
        when(catalogMapper.findTicketItem("10940", "10940_standard", visitDate))
                .thenReturn(packageTicketCatalogRow("10940", "当日成人票（1日升级2日）", 29000L, "PST202501171026761"));
        when(catalogMapper.findTicketItem("10941", "10941_standard", visitDate))
                .thenReturn(packageTicketCatalogRow("10941", "当日儿童票（1日升级2日）", 18000L, "PST20241030992423"));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAYING", "NONE", "NONE", paidAt.minusMinutes(5));
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐",
                "package",
                "brand",
                108800L,
                1,
                108800L,
                "{\"visitDate\":\"2026-08-21\",\"productType\":\"package\",\"travelers\":["
                        + "{\"name\":\"安庆\",\"idCard\":\"412728199602094512\",\"role\":\"adult\"},"
                        + "{\"name\":\"安庆二\",\"idCard\":\"412728199602094513\",\"role\":\"adult\"},"
                        + "{\"name\":\"儿童\",\"idCard\":\"412728201501014512\",\"role\":\"child\"}"
                        + "]}"
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(eq("TKT202606220001"), eq("PAYNO-1"), eq("WECHAT"), eq(paidAt))).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", "TKT202606220001")
        ));
        when(thirdPartyService.sendZhiyoubaoSms("TKT202606220001", null))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "sendSms",
                        "0",
                        "success",
                        "",
                        Map.of("orderCode", "TKT202606220001")
                ));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAYNO-1",
                "TKT202606220001",
                "WECHAT",
                "CHANNEL-TRADE-1",
                13600L,
                paidAt,
                Map.of()
        ));

        verify(thirdPartyService).sendZhiyoubaoCode(argThat(request ->
                request.ticketOrders().size() == 3
                        && request.ticketOrders().stream().allMatch(order ->
                                order.credentials() == null || order.credentials().isEmpty())
                        && request.ticketOrders().stream().filter(order -> "PST202606241171824".equals(order.goodsCode())).count() == 2
                        && request.ticketOrders().stream().filter(order -> "PST202606241171826".equals(order.goodsCode())).count() == 1
        ));
    }

    @Test
    void handlePaymentPaidShouldRefundPackageWhenZhiyoubaoIssueFails() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = new UnifiedOrderService(
                catalogMapper,
                lifecycleMapper,
                promotionClient,
                payClient,
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK"
        );
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 8, 20, 12, 46, 59, 0, ZoneOffset.ofHours(8));
        LocalDate visitDate = LocalDate.parse("2026-08-21");
        when(catalogMapper.findTicketItem("10940", "10940_standard", visitDate))
                .thenReturn(packageTicketCatalogRow("10940", "当日成人票（1日升级2日）", 29000L, "PST202501171026761"));
        when(catalogMapper.findTicketItem("10941", "10941_standard", visitDate))
                .thenReturn(packageTicketCatalogRow("10941", "当日儿童票（1日升级2日）", 18000L, "PST20241030992423"));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT20260819171440561S7222V",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "PAYING",
                "WECHAT",
                "WECHAT",
                "L1",
                1L,
                0L,
                0L,
                0L,
                1L,
                "quote-1",
                "promo-1",
                "[]",
                "PAY20260819171451dbdb2db824fd",
                "NOT_STARTED",
                "NONE",
                "安庆",
                "13585813041",
                "",
                "{}",
                paidAt.minusMinutes(1),
                paidAt.minusMinutes(1),
                paidAt.minusMinutes(1),
                null,
                "package"
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐",
                "package",
                "brand",
                1L,
                1,
                1L,
                "{\"visitDate\":\"2026-08-21\",\"productType\":\"package\",\"travelers\":["
                        + "{\"name\":\"安庆\",\"idCard\":\"412728199602094512\",\"role\":\"adult\"},"
                        + "{\"name\":\"安庆二\",\"idCard\":\"412728199602094513\",\"role\":\"adult\"},"
                        + "{\"name\":\"儿童\",\"idCard\":\"412728201501014512\",\"role\":\"child\"}"
                        + "]}"
        );
        when(lifecycleMapper.findOrderForUpdate("TKT20260819171440561S7222V")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(
                "TKT20260819171440561S7222V",
                "PAY20260819171451dbdb2db824fd",
                "WECHAT",
                paidAt
        )).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT20260819171440561S7222V")).thenReturn(List.of(item));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of()));
        when(thirdPartyService.sendZhiyoubaoCode(any()))
                .thenThrow(new BizException("ORDER_ZHIYOUBAO_ISSUE_FAILED", "下单失败：商品编码不存在，请联系提供方确认"));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "refundNo", "RF-TEST-1",
                "refundStatus", "SUCCESS",
                "payRefundNo", "PR-TEST-1"
        )));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY20260819171451dbdb2db824fd",
                "TKT20260819171440561S7222V",
                "WECHAT",
                "CHANNEL-TRADE-1",
                1L,
                paidAt,
                Map.of()
        ));

        verify(lifecycleMapper).insertRefund(
                any(),
                eq("TKT20260819171440561S7222V"),
                any(),
                any(),
                eq(1L),
                eq("PROCESSING"),
                eq("ZHIYOUBAO_ISSUE_FAILED"),
                any(),
                any()
        );
        verify(payClient).refund(any());
        verify(thirdPartyService).sendChuanglanTicketIssueFailedSms(any());
    }

    @Test
    void handlePaymentPaidShouldOmitCredentialsForAnnualPassPstEvenIfLocalRealNameRequired() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 21, 13, 14, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAID", "FULFILLING", "NONE", paidAt.minusMinutes(5));
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "11060",
                "TICKET",
                "十周年限定单人年卡",
                "annualPass",
                "",
                13600L,
                1,
                13600L,
                "{\"skuId\":\"11060_standard\",\"skuName\":\"标准票\","
                        + "\"cardRule\":\"{\\\"validMonths\\\":12,\\\"activationRequired\\\":true}\","
                        + "\"entryMethods\":\"[\\\"ID_CARD\\\",\\\"PHYSICAL_CARD\\\"]\","
                        + "\"fulfillmentType\":\"ANNUAL_CARD_ASSET\","
                        + "\"productType\":\"annualPass\","
                        + "\"categorySection\":\"annualPass\","
                        + "\"productCode\":\"11060\","
                        + "\"realNameRequired\":\"true\","
                        + "\"holderName\":\"张信云\","
                        + "\"holderMobile\":\"15366055126\","
                        + "\"holderIdCard\":\"341181198811295615\","
                        + "\"visitDate\":\"2026-07-21\","
                        + "\"zhiyoubaoGoodsCode\":\"PST20161110078615\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(eq("TKT202606220001"), eq("PAYNO-1"), eq("WECHAT"), eq(paidAt))).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findMemberNo("openid-test", "15366055126")).thenReturn("MBR_HKP_ANNUAL_1");
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", "TKT202606220001")
        ));
        when(thirdPartyService.sendZhiyoubaoSms("TKT202606220001", null))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "sendSms",
                        "0",
                        "success",
                        "",
                        Map.of("orderCode", "TKT202606220001")
                ));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAYNO-1",
                "TKT202606220001",
                "WECHAT",
                "CHANNEL-TRADE-1",
                13600L,
                paidAt,
                Map.of()
        ));

        verify(thirdPartyService).sendZhiyoubaoCode(argThat(request ->
                request.ticketOrders().size() == 1
                        && "PST20161110078615".equals(request.ticketOrders().get(0).goodsCode())
                        && (request.ticketOrders().get(0).credentials() == null
                        || request.ticketOrders().get(0).credentials().isEmpty())
        ));
    }

    @Test
    void handlePaymentPaidShouldKeepTicketIssuedWhenZhiyoubaoSmsThrows() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        String orderNo = "TKT2026071416401027085222W";
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 14, 16, 40, 17, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow(
                orderNo,
                "PAID",
                "FULFILLING",
                "NONE",
                paidAt.minusMinutes(5)
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "10942",
                "TICKET",
                "优待票（1日升级2日）",
                "ticket",
                "brand",
                13600L,
                1,
                13600L,
                "{\"visitDate\":\"2026-07-15\",\"productCode\":\"10942\","
                        + "\"skuId\":\"10942_standard\",\"skuName\":\"标准票\","
                        + "\"zhiyoubaoGoodsCode\":\"PST20161110078616\"}"
        );

        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(orderNo, "PAYNO-1", "WECHAT", paidAt)).thenReturn(1);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(item));
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", orderNo)
        ));
        when(thirdPartyService.sendZhiyoubaoSms(orderNo, null))
                .thenThrow(new BizException("ORDER_ZHIYOUBAO_SEND_SMS_FAILED", "短信网关暂时不可用"));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAYNO-1",
                orderNo,
                "WECHAT",
                "HKP-SMS-TEST-1",
                13600L,
                paidAt,
                Map.of()
        ));

        verify(thirdPartyService).sendZhiyoubaoSms(orderNo, null);
        verify(lifecycleMapper).updateStatus(
                orderNo,
                List.of("PAID", "FULFILLING"),
                "WAIT_USE",
                "WAIT_USE",
                null,
                null
        );
        verify(lifecycleMapper, never()).insertStatusEvent(
                eq(orderNo),
                eq("FULFILLMENT_FAILED"),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class)
        );
        verify(payClient, never()).refund(any());
        verify(promotionClient, never()).refundReturnCoupons(any());
    }

    @Test
    void handlePaymentPaidShouldNotCreateMissingTicketFromIncompleteZhiyoubaoResponse() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                thirdPartyService
        );
        String orderNo = "TKT202606220001";
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 13, 16, 8, 42, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAID", "FULFILLING", "NONE", paidAt.minusMinutes(1));
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-TICKET-NIGHT-001",
                "TICKET",
                "夜公园票",
                "ticket",
                "HKP",
                6800L,
                2,
                13600L,
                "{\"visitDate\":\"2026-07-13\",\"productCode\":\"HKP-TICKET-NIGHT\","
                        + "\"zhiyoubaoGoodsCode\":\"PST20150615012784\"}"
        );
        String firstTicketNo = orderNo + "-LINE-1-1";
        String secondTicketNo = orderNo + "-LINE-1-2";
        String aggregateOrderCode = orderNo + "-LINE-1";
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(orderNo, "PAY-HKP-001", "WECHAT", paidAt)).thenReturn(1);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(item));
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "SEND_CODE_RES",
                "0",
                "成功",
                "",
                Map.of("orderCode", firstTicketNo),
                List.of(Map.of("orderCode", firstTicketNo, "quantity", "1")),
                List.of()
        ));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY-HKP-001",
                orderNo,
                "WECHAT",
                "CHANNEL-HKP-001",
                13600L,
                paidAt,
                Map.of()
        ));

        verify(lifecycleMapper, never()).findTicketInstanceByTicketNo(firstTicketNo);
        verify(lifecycleMapper, never()).findTicketInstanceByTicketNo(secondTicketNo);
        verify(lifecycleMapper, times(2)).updateFulfillment(
                any(String.class),
                eq("FAILED"),
                eq(orderNo),
                eq(null),
                any(String.class),
                argThat(error -> error != null && error.contains(aggregateOrderCode))
        );
        verify(thirdPartyService, never()).sendZhiyoubaoSms(any(String.class), any());
    }

    @Test
    void handlePaymentPaidShouldCreateAnnualCardAssetWhenCardRuleUsesLooseMapString() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 6, 25, 18, 14, 20, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAID", "FULFILLING", "NONE", paidAt.minusMinutes(1));
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "11060",
                "TICKET",
                "十周年单人年卡",
                "annualPass",
                "",
                100L,
                1,
                100L,
                "{\"skuId\":\"11060_standard\",\"skuName\":\"标准票\","
                        + "\"cardRule\":\"{validMonths=12, entryMethods=[ID_CARD, PHYSICAL_CARD], "
                        + "activationMode=OFFLINE_FACE_ACTIVATION, activationRequired=true}\","
                        + "\"entryMethods\":\"[\\\"ID_CARD\\\",\\\"PHYSICAL_CARD\\\"]\","
                        + "\"fulfillmentType\":\"ANNUAL_CARD_ASSET\","
                        + "\"productType\":\"annualPass\","
                        + "\"categorySection\":\"annualPass\","
                        + "\"productCode\":\"11060\","
                        + "\"usageInstructionHtml\":\"<p>按老后台门票策略购买和使用。</p>\","
                        + "\"holderName\":\"微信用户\","
                        + "\"holderMobile\":\"13451896732\","
                        + "\"holderIdCard\":\"321181198911295615\","
                        + "\"visitDate\":\"2026-06-26\","
                        + "\"zhiyoubaoGoodsCode\":\"PST20161110078615\"}"
        );
        ArgumentCaptor<String> cardRuleSnapshot = ArgumentCaptor.forClass(String.class);

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid("TKT202606220001", "PAYNO-1", "WECHAT", paidAt)).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findMemberNo("openid-test", "13451896732")).thenReturn("MBR_A1330DA3B4AD4BF5");
        when(thirdPartyService.sendZhiyoubaoCode(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("orderCode", "TKT202606220001")
        ));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAYNO-1",
                "TKT202606220001",
                "WECHAT",
                "CHANNEL-TRADE-1",
                13600L,
                paidAt,
                Map.of()
        ));

        verify(lifecycleMapper).upsertAnnualCardAsset(
                any(String.class),
                any(String.class),
                eq("MBR_A1330DA3B4AD4BF5"),
                eq("external-user-1"),
                eq("openid-test"),
                eq("11060"),
                eq("十周年单人年卡"),
                eq("11060_standard"),
                eq("标准票"),
                eq("微信用户"),
                eq("13451896732"),
                eq("321181198911295615"),
                any(String.class),
                eq("TKT202606220001"),
                eq("LINE-1"),
                eq("[\"ID_CARD\",\"PHYSICAL_CARD\"]"),
                eq("<p>按老后台门票策略购买和使用。</p>"),
                cardRuleSnapshot.capture(),
                any(String.class),
                any(String.class),
                eq("order-service"),
                any(OffsetDateTime.class)
        );
        assertThat(cardRuleSnapshot.getValue())
                .contains("\"validMonths\":12")
                .contains("\"entryMethods\":[\"ID_CARD\",\"PHYSICAL_CARD\"]")
                .contains("\"activationRequired\":true");
        verify(lifecycleMapper).insertFulfillment(
                any(String.class),
                eq("TKT202606220001"),
                eq("LINE-1"),
                eq("TICKET"),
                eq("ANNUAL_CARD_ASSET"),
                eq("WAIT_USE"),
                eq("MEMBER"),
                any(String.class),
                any(String.class),
                any(String.class),
                eq(null)
        );
        // 年卡除本地资产履约外也要推送智游宝出票：买 1 件单人年卡推 1 张对应商品码。
        verify(thirdPartyService).sendZhiyoubaoCode(argThat(request ->
                request.ticketOrders().size() == 1
                        && request.ticketOrders().get(0).quantity() == 1
                        && "TKT202606220001-LINE-1".equals(request.ticketOrders().get(0).orderCode())
                        && "PST20161110078615".equals(request.ticketOrders().get(0).goodsCode())
                        && (request.ticketOrders().get(0).credentials() == null
                        || request.ticketOrders().get(0).credentials().isEmpty())
        ));
    }

    @Test
    void createRefundApplicationShouldWaitForAdminAndReturnZhiyoubaoWithoutCallingPayment() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 15, 17, 15, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-TICKET-CHILD-001",
                "TICKET",
                "当日儿童票（1日升级2日）",
                "ticket",
                "HKP",
                47000L,
                2,
                94000L,
                "{\"visitDate\":\"2026-07-15\",\"zhiyoubaoGoodsCode\":\"PST20150615012784\"}"
        );
        String aggregateOrderCode = "TKT202606220001-LINE-1";
        OrderLifecycleMapper.FulfillmentRow firstTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                aggregateOrderCode,
                aggregateOrderCode + "-1",
                "{\"fields\":{\"subOrderCode\":\"" + aggregateOrderCode
                        + "\",\"aggregateQuantity\":\"2\",\"ticketIndex\":\"1\",\"usedNum\":\"0\",\"totalNum\":\"2\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow secondTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-2",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                aggregateOrderCode,
                aggregateOrderCode + "-2",
                "{\"fields\":{\"subOrderCode\":\"" + aggregateOrderCode
                        + "\",\"aggregateQuantity\":\"2\",\"ticketIndex\":\"2\",\"usedNum\":\"0\",\"totalNum\":\"2\"}}",
                null
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(firstTicket, secondTicket));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                "<PWBResponse><returnNum>0</returnNum></PWBResponse>",
                Map.of("returnNum", "0")
        ));
        when(thirdPartyService.returnZhiyoubaoTicket(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RETREAT-MINI-001")
        ));

        OrderOperationResponse response = service.createRefundApplication(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, List.of(), "小程序申请退款"),
                "mini-program-order-refund"
        );

        assertThat(response.operation()).isEqualTo("REFUND_APPLY");
        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
        verify(lifecycleMapper).insertAftersaleApplication(
                any(String.class),
                eq("TKT202606220001"),
                eq("ticket"),
                eq("refund"),
                eq("pendingReview"),
                argThat(payload -> payload.contains("小程序申请退款")),
                eq("mini-program"),
                any(OffsetDateTime.class)
        );
        verify(payClient, never()).refund(any());
        verify(thirdPartyService).queryZhiyoubaoOrder("TKT202606220001");
        verify(thirdPartyService).returnZhiyoubaoTicket(argThat(request ->
                aggregateOrderCode.equals(request.orderCode()) && request.returnNum() == 2
        ));
        verify(thirdPartyService, never()).batchReturnZhiyoubaoTickets(any());
    }

    @Test
    void createRefundApplicationShouldReturnZhiyoubaoForPackageWholeOrderMiniProgramApply() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        PackageOrderFulfillmentService packageOrderFulfillmentService = mock(PackageOrderFulfillmentService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        service.setPackageOrderFulfillmentService(packageOrderFulfillmentService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 8, 26, 1, 11, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT202608260110221459J2228",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "WECHAT",
                "L3",
                108800L,
                0L,
                0L,
                0L,
                108800L,
                "quote-1",
                "",
                "[]",
                "PAY20260826011022",
                "WAIT_USE",
                "NONE",
                "张信云",
                "13451896732",
                "",
                "{\"productType\":\"package\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐",
                "package",
                "brand",
                108800L,
                1,
                108800L,
                "{\"productType\":\"package\"}"
        );
        OrderLifecycleMapper.FulfillmentRow ticket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-PKG-1",
                "TKT202608260110221459J2228",
                "1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202608260110221459J2228-1-1",
                "TKT202608260110221459J2228-1-1",
                "{\"fields\":{\"orderCode\":\"TKT202608260110221459J2228\",\"subOrderCode\":\"TKT202608260110221459J2228-1-1\"}}",
                null
        );
        Map<String, Integer> wholePackageItems = Map.of(
                "PKG_ITEM_TICKET_2", 1,
                "PKG_ITEM_DINING_1", 1,
                "PKG_ITEM_PHOTO_3", 1
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202608260110221459J2228")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202608260110221459J2228")).thenReturn(List.of(item));
        when(lifecycleMapper.findLatestRefundApplication("TKT202608260110221459J2228")).thenReturn(null);
        when(lifecycleMapper.sumSuccessfulRefundAmountCent("TKT202608260110221459J2228")).thenReturn(0L);
        when(packageOrderFulfillmentService.packageItemNos("TKT202608260110221459J2228"))
                .thenReturn(wholePackageItems.keySet());
        when(packageOrderFulfillmentService.allRefundablePackageItems("TKT202608260110221459J2228", false))
                .thenReturn(wholePackageItems);
        when(packageOrderFulfillmentService.coversRemainingPaidItems(eq("TKT202608260110221459J2228"), any()))
                .thenReturn(true);
        when(packageOrderFulfillmentService.giftItemNos("TKT202608260110221459J2228"))
                .thenReturn(Set.of("PKG_ITEM_MASCOT_5"));
        when(packageOrderFulfillmentService.includesZhiyoubaoTicketItem(eq("TKT202608260110221459J2228"), any()))
                .thenReturn(true);
        when(lifecycleMapper.findFulfillments("TKT202608260110221459J2228", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(ticket));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202608260110221459J2228")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                "<PWBResponse><returnNum>0</returnNum></PWBResponse>",
                Map.of("returnNum", "0")
        ));
        when(thirdPartyService.returnZhiyoubaoTicket(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RETREAT-PKG-WHOLE-001")
        ));

        OrderOperationResponse response = service.createRefundApplication(
                "external-user-1",
                "TKT202608260110221459J2228",
                new OrderRefundRequest(null, List.of(), "用户小程序申请退款"),
                "mini-program-order-refund"
        );

        assertThat(response.operation()).isEqualTo("REFUND_APPLY");
        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
        verify(packageOrderFulfillmentService).allRefundablePackageItems("TKT202608260110221459J2228", false);
        verify(packageOrderFulfillmentService).markItemsStatus(
                eq("TKT202608260110221459J2228"),
                argThat(itemNos -> itemNos.contains("PKG_ITEM_TICKET_2") && itemNos.contains("PKG_ITEM_DINING_1")),
                eq("REFUNDING")
        );
        verify(thirdPartyService).returnZhiyoubaoTicket(argThat(request ->
                "TKT202608260110221459J2228-1-1".equals(request.orderCode()) && request.returnNum() == 1
        ));
        verify(payClient, never()).refund(any());
    }

    @Test
    void createRefundApplicationShouldReturnAllPackageZhiyoubaoTicketsAndVoidFastPassQr() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        PackageOrderFulfillmentService packageOrderFulfillmentService = mock(PackageOrderFulfillmentService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        service.setPackageOrderFulfillmentService(packageOrderFulfillmentService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 9, 1, 14, 29, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT202608311931469259J222G",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "WECHAT",
                "L3",
                108800L,
                0L,
                0L,
                0L,
                108800L,
                "quote-1",
                "",
                "[]",
                "PAY20260831193146",
                "WAIT_USE",
                "NONE",
                "崔晓璐",
                "15618789180",
                "",
                "{\"productType\":\"package\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐",
                "package",
                "brand",
                108800L,
                1,
                108800L,
                "{\"productType\":\"package\"}"
        );
        OrderLifecycleMapper.FulfillmentRow firstTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-1",
                "TKT202608311931469259J222G",
                "1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202608311931469259J222G-1-1",
                "TKT202608311931469259J222G-1-1",
                "{\"fields\":{\"subOrderCode\":\"TKT202608311931469259J222G-1-1\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow secondTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-2",
                "TKT202608311931469259J222G",
                "1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202608311931469259J222G-1-2",
                "TKT202608311931469259J222G-1-2",
                "{\"fields\":{\"subOrderCode\":\"TKT202608311931469259J222G-1-2\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow thirdTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-3",
                "TKT202608311931469259J222G",
                "1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202608311931469259J222G-1-3",
                "TKT202608311931469259J222G-1-3",
                "{\"fields\":{\"subOrderCode\":\"TKT202608311931469259J222G-1-3\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow fastPassFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-FAST-1",
                "TKT202608311931469259J222G",
                "PKG-PKG_ITEM_MASCOT_5-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "LOCAL",
                "TK202608311931590309J222C",
                "TK202608311931590309J222C",
                "{}",
                null
        );
        OrderLifecycleMapper.TicketInstanceRow fastPassInstance = new OrderLifecycleMapper.TicketInstanceRow(
                "TK202608311931590309J222C",
                "TKT202608311931469259J222G",
                "80元明星见面会（派对秀场）",
                "unused",
                1,
                1,
                0,
                "none"
        );
        OrderLifecycleMapper.TicketInstanceRow zhiyoubaoInstance = new OrderLifecycleMapper.TicketInstanceRow(
                "TKT202608311931469259J222G-1-1",
                "TKT202608311931469259J222G",
                "成人票（1日升级2日）",
                "unused",
                1,
                1,
                0,
                "none"
        );
        Map<String, Integer> selectedItems = Map.of(
                "PKG_ITEM_TICKET_2", 1,
                "PKG_ITEM_DINING_1", 1,
                "PKG_ITEM_PHOTO_3", 1
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202608311931469259J222G")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202608311931469259J222G")).thenReturn(List.of(item));
        when(lifecycleMapper.findLatestRefundApplication("TKT202608311931469259J222G")).thenReturn(null);
        when(lifecycleMapper.sumSuccessfulRefundAmountCent("TKT202608311931469259J222G")).thenReturn(0L);
        when(packageOrderFulfillmentService.packageItemNos("TKT202608311931469259J222G"))
                .thenReturn(Set.of(
                        "PKG_ITEM_TICKET_2",
                        "PKG_ITEM_DINING_1",
                        "PKG_ITEM_PHOTO_3",
                        "PKG_ITEM_MASCOT_5"
                ));
        when(packageOrderFulfillmentService.allRefundablePackageItems("TKT202608311931469259J222G", false))
                .thenReturn(selectedItems);
        when(packageOrderFulfillmentService.suggestedRefundAmountCent(eq("TKT202608311931469259J222G"), any(), anyLong()))
                .thenReturn(108800L);
        when(packageOrderFulfillmentService.coversRemainingPaidItems(eq("TKT202608311931469259J222G"), any()))
                .thenReturn(true);
        when(packageOrderFulfillmentService.giftItemNos("TKT202608311931469259J222G"))
                .thenReturn(Set.of("PKG_ITEM_MASCOT_5"));
        when(packageOrderFulfillmentService.includesZhiyoubaoTicketItem(eq("TKT202608311931469259J222G"), any()))
                .thenReturn(true);
        when(lifecycleMapper.findFulfillments("TKT202608311931469259J222G", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(firstTicket, secondTicket, thirdTicket));
        when(lifecycleMapper.findFulfillments("TKT202608311931469259J222G", "TICKET", null))
                .thenReturn(List.of(firstTicket, secondTicket, thirdTicket, fastPassFulfillment));
        when(lifecycleMapper.findTicketInstancesByOrderNo("TKT202608311931469259J222G"))
                .thenReturn(List.of(fastPassInstance, zhiyoubaoInstance));
        when(lifecycleMapper.updateTicketInstanceVoided(any(), any(), any())).thenReturn(1);
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202608311931469259J222G")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                "<PWBResponse><returnNum>0</returnNum></PWBResponse>",
                Map.of("returnNum", "0")
        ));
        when(thirdPartyService.batchReturnZhiyoubaoTickets(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RETREAT-PKG-ALL-3")
        ));

        OrderOperationResponse response = service.createRefundApplication(
                "external-user-1",
                "TKT202608311931469259J222G",
                new OrderRefundRequest(null, List.of(), "用户小程序申请退款"),
                "mini-program-order-refund"
        );

        assertThat(response.operation()).isEqualTo("REFUND_APPLY");
        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
        verify(thirdPartyService).batchReturnZhiyoubaoTickets(argThat(items ->
                items != null
                        && items.size() == 3
                        && items.stream().mapToInt(itemRow -> itemRow.returnNum()).sum() == 3
        ));
        verify(thirdPartyService, never()).returnZhiyoubaoTicket(any());
        verify(lifecycleMapper).updateTicketInstanceVoided(eq("TK202608311931590309J222C"), eq("order-service"), any());
        verify(lifecycleMapper).updateTicketInstanceVoided(eq("TKT202608311931469259J222G-1-1"), eq("order-service"), any());
        verify(payClient, never()).refund(any());
    }

    @Test
    void rejectRefundApplicationShouldRestoreLocalFastPassQrOnly() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        PackageOrderFulfillmentService packageOrderFulfillmentService = mock(PackageOrderFulfillmentService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), mock(OrderPayClient.class), mock(OrderThirdPartyService.class));
        service.setPackageOrderFulfillmentService(packageOrderFulfillmentService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 9, 1, 15, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT202608311931469259J222G",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "WECHAT",
                "L3",
                108800L,
                0L,
                0L,
                0L,
                108800L,
                "quote-1",
                "",
                "[]",
                "PAY20260831193146",
                "WAIT_USE",
                "NONE",
                "崔晓璐",
                "15618789180",
                "",
                "{\"productType\":\"package\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
        OrderLifecycleMapper.AftersaleApplicationRow application = new OrderLifecycleMapper.AftersaleApplicationRow(
                "RF2026090114295112485222G",
                "pendingReview",
                "{\"orderNo\":\"TKT202608311931469259J222G\",\"packageRefundItems\":[{\"itemNo\":\"PKG_ITEM_TICKET_2\"}]}",
                updatedAt,
                updatedAt
        );
        OrderLifecycleMapper.FulfillmentRow fastPassFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-FAST-1",
                "TKT202608311931469259J222G",
                "PKG-PKG_ITEM_MASCOT_5-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "LOCAL",
                "TK202608311931590309J222C",
                "TK202608311931590309J222C",
                "{}",
                null
        );
        OrderLifecycleMapper.TicketInstanceRow fastPassInstance = new OrderLifecycleMapper.TicketInstanceRow(
                "TK202608311931590309J222C",
                "TKT202608311931469259J222G",
                "80元明星见面会（派对秀场）",
                "voided",
                1,
                0,
                0,
                "processing"
        );
        OrderLifecycleMapper.TicketInstanceRow zhiyoubaoInstance = new OrderLifecycleMapper.TicketInstanceRow(
                "TKT202608311931469259J222G-1-1",
                "TKT202608311931469259J222G",
                "成人票（1日升级2日）",
                "voided",
                1,
                0,
                0,
                "processing"
        );
        when(lifecycleMapper.findOrder("external-user-1", "TKT202608311931469259J222G")).thenReturn(row);
        when(lifecycleMapper.findAftersaleApplication("RF2026090114295112485222G")).thenReturn(application);
        when(packageOrderFulfillmentService.refundingItemNos("TKT202608311931469259J222G"))
                .thenReturn(Set.of("PKG_ITEM_TICKET_2", "PKG_ITEM_MASCOT_5"));
        when(packageOrderFulfillmentService.giftItemNos("TKT202608311931469259J222G"))
                .thenReturn(Set.of("PKG_ITEM_MASCOT_5"));
        when(lifecycleMapper.findTicketInstancesByOrderNo("TKT202608311931469259J222G"))
                .thenReturn(List.of(fastPassInstance, zhiyoubaoInstance));
        when(lifecycleMapper.findFulfillments("TKT202608311931469259J222G", "TICKET", null))
                .thenReturn(List.of(fastPassFulfillment));
        when(lifecycleMapper.restoreTicketInstanceAfterRefundReject(eq("TK202608311931590309J222C"), any(), any()))
                .thenReturn(1);

        OrderOperationResponse response = service.rejectRefundApplication(
                "external-user-1",
                "TKT202608311931469259J222G",
                "RF2026090114295112485222G",
                "驳回"
        );

        assertThat(response.operation()).isEqualTo("REFUND_REJECT");
        verify(lifecycleMapper).restoreTicketInstanceAfterRefundReject(
                eq("TK202608311931590309J222C"),
                eq("order-service"),
                any()
        );
        verify(lifecycleMapper, never()).restoreTicketInstanceAfterRefundReject(
                eq("TKT202608311931469259J222G-1-1"),
                any(),
                any()
        );
    }

    @Test
    void createRefundApplicationShouldReturnOnlySelectedQuantityToZhiyoubao() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 30, 11, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-TICKET-CHILD-001",
                "TICKET",
                "当日儿童票（1日升级2日）",
                "ticket",
                "HKP",
                6800L,
                2,
                13600L,
                "{\"visitDate\":\"2026-07-30\",\"zhiyoubaoGoodsCode\":\"PST20150615012784\"}"
        );
        String aggregateOrderCode = "TKT202606220001-LINE-1";
        OrderLifecycleMapper.FulfillmentRow firstTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                aggregateOrderCode,
                aggregateOrderCode + "-1",
                "{\"fields\":{\"subOrderCode\":\"" + aggregateOrderCode
                        + "\",\"aggregateQuantity\":\"2\",\"ticketIndex\":\"1\",\"usedNum\":\"0\",\"totalNum\":\"2\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow secondTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-2",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                aggregateOrderCode,
                aggregateOrderCode + "-2",
                "{\"fields\":{\"subOrderCode\":\"" + aggregateOrderCode
                        + "\",\"aggregateQuantity\":\"2\",\"ticketIndex\":\"2\",\"usedNum\":\"0\",\"totalNum\":\"2\"}}",
                null
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(firstTicket, secondTicket));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(firstTicket, secondTicket));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                "<PWBResponse><returnNum>0</returnNum></PWBResponse>",
                Map.of("returnNum", "0")
        ));
        when(thirdPartyService.returnZhiyoubaoTicket(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RETREAT-PARTIAL-001")
        ));

        OrderOperationResponse response = service.createRefundApplication(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(
                        null,
                        List.of(),
                        "管理端部分退 1 张",
                        List.of(new OrderRefundItemRequest("LINE-1", 1))
                ),
                "admin-manual-refund"
        );

        assertThat(response.operation()).isEqualTo("REFUND_APPLY");
        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
        verify(lifecycleMapper).insertAftersaleApplication(
                any(String.class),
                eq("TKT202606220001"),
                eq("ticket"),
                eq("refund"),
                eq("pendingReview"),
                argThat(payload -> payload.contains("\"quantity\":1") && payload.contains("refundItems")),
                eq("admin"),
                any(OffsetDateTime.class)
        );
        verify(thirdPartyService).returnZhiyoubaoTicket(argThat(request ->
                aggregateOrderCode.equals(request.orderCode()) && request.returnNum() == 1
        ));
        verify(payClient, never()).refund(any());
    }

    @Test
    void refundShouldOnlyCloseSelectedTicketLineAndKeepFastPassOpen() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 30, 11, 10, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow ticketItem = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "10940",
                "TICKET",
                "当日成人票",
                "ticket",
                "brand",
                8800L,
                1,
                8800L,
                "{\"visitDate\":\"2026-07-30\",\"productType\":\"doubleDay\",\"zhiyoubaoGoodsCode\":\"PST202501171026761\"}"
        );
        OrderLifecycleMapper.OrderItemRow fastPassItem = new OrderLifecycleMapper.OrderItemRow(
                "LINE-2",
                "TICKET_FAST_PASS_RAFT",
                "TICKET",
                "欢乐漂流天使速享卡",
                "fastPass",
                "",
                4800L,
                1,
                4800L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"fastPass\",\"categorySection\":\"fastPass\"}"
        );
        OrderLifecycleMapper.FulfillmentRow ticketFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1",
                "TKT202606220001-LINE-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow fastPassFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-FAST-1",
                "TKT202606220001",
                "LINE-2",
                "TICKET",
                "LOCAL_FAST_PASS_VOUCHER",
                "WAIT_USE",
                "LOCAL",
                "TK202607300003",
                "TK202607300003",
                "{\"fields\":{\"ticketCode\":\"TK202607300003\",\"voucherCode\":\"TK202607300003\"}}",
                null
        );
        OrderLifecycleMapper.TicketInstanceRow fastPassInstance = new OrderLifecycleMapper.TicketInstanceRow(
                "TK202607300003",
                "TKT202606220001",
                "欢乐漂流天使速享卡",
                "unused",
                1,
                1,
                0,
                "none"
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(ticketItem, fastPassItem));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(ticketFulfillment, fastPassFulfillment));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(ticketFulfillment));
        when(lifecycleMapper.findTicketInstancesByOrderNo("TKT202606220001")).thenReturn(List.of(fastPassInstance));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                "<PWBResponse><returnNum>0</returnNum></PWBResponse>",
                Map.of("returnNum", "0")
        ));
        when(thirdPartyService.returnZhiyoubaoTicket(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RETREAT-MIXED-001")
        ));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PAY-REFUND-PARTIAL-001",
                "status", "SUCCESS"
        )));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(
                        8800L,
                        List.of("LINE-1"),
                        "只退门票保留快速通",
                        List.of(new OrderRefundItemRequest("LINE-1", 1))
                ),
                "ADMIN",
                "admin-config"
        );

        assertThat(response.status()).isEqualTo("PART_REFUNDED");
        verify(lifecycleMapper).updateFulfillmentFromCallback(
                eq("FF-ZYB-1"),
                eq("REFUNDED"),
                any(),
                any(String.class),
                eq(null)
        );
        verify(lifecycleMapper, never()).updateFulfillmentFromCallback(
                eq("FF-FAST-1"),
                any(),
                any(),
                any(),
                any()
        );
        verify(lifecycleMapper, never()).updateTicketInstanceRefunded(any(), any(), any());
        verify(thirdPartyService).returnZhiyoubaoTicket(argThat(request ->
                "TKT202606220001-LINE-1".equals(request.orderCode()) && request.returnNum() == 1
        ));
    }

    @Test
    void adminRefundShouldKeepPackagePartialWhenAmountEqualsPayable() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        PackageOrderFulfillmentService packageOrderFulfillmentService = mock(PackageOrderFulfillmentService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        service.setPackageOrderFulfillmentService(packageOrderFulfillmentService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 8, 24, 18, 20, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT20260824175222624S7222A",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "WECHAT",
                "L3",
                1L,
                0L,
                0L,
                0L,
                1L,
                "quote-1",
                "",
                "[]",
                "PAY20260824175222624",
                "WAIT_USE",
                "NONE",
                "张信云",
                "15366055126",
                "",
                "{\"productType\":\"package\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐",
                "package",
                "brand",
                1L,
                1,
                1L,
                "{\"productType\":\"package\"}"
        );
        OrderLifecycleMapper.FulfillmentRow ticket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-PKG-1",
                "TKT20260824175222624S7222A",
                "1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT20260824175222624S7222A-1",
                "TKT20260824175222624S7222A-1",
                "{\"fields\":{\"orderCode\":\"TKT20260824175222624S7222A\",\"subOrderCode\":\"TKT20260824175222624S7222A-1\"}}",
                null
        );
        when(lifecycleMapper.findOrderForUpdate("TKT20260824175222624S7222A")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT20260824175222624S7222A")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT20260824175222624S7222A", "TICKET", null))
                .thenReturn(List.of(ticket));
        when(lifecycleMapper.findFulfillments("TKT20260824175222624S7222A", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(ticket));
        when(lifecycleMapper.sumSuccessfulRefundAmountCent("TKT20260824175222624S7222A")).thenReturn(0L);
        when(packageOrderFulfillmentService.packageItemNos("TKT20260824175222624S7222A"))
                .thenReturn(Set.of("PKG_ITEM_TICKET_2", "PKG_ITEM_DINING_1"));
        when(packageOrderFulfillmentService.validatePackageRefundItems(eq("TKT20260824175222624S7222A"), any(), eq(true)))
                .thenReturn(Map.of("PKG_ITEM_TICKET_2", 1));
        when(packageOrderFulfillmentService.coversAllUnusedItems(eq("TKT20260824175222624S7222A"), any()))
                .thenReturn(false);
        when(packageOrderFulfillmentService.includesZhiyoubaoTicketItem(eq("TKT20260824175222624S7222A"), any()))
                .thenReturn(true);
        when(thirdPartyService.queryZhiyoubaoOrder("TKT20260824175222624S7222A")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                "<PWBResponse><returnNum>0</returnNum></PWBResponse>",
                Map.of("returnNum", "0")
        ));
        when(thirdPartyService.returnZhiyoubaoTicket(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RETREAT-PKG-PARTIAL-001")
        ));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PAY-REFUND-PKG-PARTIAL-001",
                "status", "SUCCESS"
        )));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "TKT20260824175222624S7222A",
                new OrderRefundRequest(
                        1L,
                        List.of("PKG_ITEM_TICKET_2"),
                        "后台审核部分退门票",
                        List.of(new OrderRefundItemRequest("PKG_ITEM_TICKET_2", 1))
                ),
                "ADMIN",
                "admin-config"
        );

        assertThat(response.status()).isEqualTo("PART_REFUNDED");
        verify(lifecycleMapper).updateStatus(
                eq("TKT20260824175222624S7222A"),
                eq(List.of("WAIT_USE")),
                eq("PART_REFUNDED"),
                eq(null),
                eq("PART_REFUNDED"),
                eq(null)
        );
        verify(packageOrderFulfillmentService).markItemsStatus(
                eq("TKT20260824175222624S7222A"),
                eq(Set.of("PKG_ITEM_TICKET_2")),
                eq("REFUNDED")
        );
        verify(promotionClient, never()).voidPackageGrantCoupons(any());
        verify(lifecycleMapper, never()).markPackageFulfillmentUsed(any(), eq("PKG_ITEM_DINING_1"), anyInt(), any());
    }

    @Test
    void createRefundApplicationShouldAllowPackageContinueWhenRemainingAmountIsZero() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        PackageOrderFulfillmentService packageOrderFulfillmentService = mock(PackageOrderFulfillmentService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        service.setPackageOrderFulfillmentService(packageOrderFulfillmentService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 8, 24, 19, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT20260824175222624S7222A",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "PART_REFUNDED",
                "WECHAT",
                "WECHAT",
                "L3",
                1L,
                0L,
                0L,
                0L,
                1L,
                "quote-1",
                "",
                "[]",
                "PAY20260824175222624",
                "REFUNDED",
                "PART_REFUNDED",
                "张信云",
                "15366055126",
                "",
                "{\"productType\":\"package\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐",
                "package",
                "brand",
                1L,
                1,
                1L,
                "{\"productType\":\"package\"}"
        );
        when(lifecycleMapper.findOrderForUpdate("TKT20260824175222624S7222A")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT20260824175222624S7222A")).thenReturn(List.of(item));
        when(lifecycleMapper.findLatestRefundApplication("TKT20260824175222624S7222A")).thenReturn(null);
        when(lifecycleMapper.sumSuccessfulRefundAmountCent("TKT20260824175222624S7222A")).thenReturn(1L);
        when(packageOrderFulfillmentService.hasRefundableUnusedItems("TKT20260824175222624S7222A")).thenReturn(true);
        when(packageOrderFulfillmentService.packageItemNos("TKT20260824175222624S7222A"))
                .thenReturn(Set.of("PKG_ITEM_TICKET_2", "PKG_ITEM_DINING_1"));
        when(packageOrderFulfillmentService.validatePackageRefundItems(eq("TKT20260824175222624S7222A"), any(), eq(false)))
                .thenReturn(Map.of("PKG_ITEM_DINING_1", 1));
        when(packageOrderFulfillmentService.suggestedRefundAmountCent(eq("TKT20260824175222624S7222A"), any(), eq(0L)))
                .thenReturn(0L);

        OrderOperationResponse response = service.createRefundApplication(
                "external-user-1",
                "TKT20260824175222624S7222A",
                new OrderRefundRequest(
                        0L,
                        List.of("PKG_ITEM_DINING_1"),
                        "继续退剩余餐饮",
                        List.of(new OrderRefundItemRequest("PKG_ITEM_DINING_1", 1))
                ),
                "admin-manual-refund"
        );

        assertThat(response.operation()).isEqualTo("REFUND_APPLY");
        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
        verify(lifecycleMapper).insertAftersaleApplication(
                any(String.class),
                eq("TKT20260824175222624S7222A"),
                eq("ticket"),
                eq("refund"),
                eq("pendingReview"),
                any(),
                eq("admin"),
                any(OffsetDateTime.class)
        );
        verify(payClient, never()).refund(any());
    }

    @Test
    void refundShouldVoidRemainingPackageItemsWhenPayableAlreadyRefunded() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        PackageOrderFulfillmentService packageOrderFulfillmentService = mock(PackageOrderFulfillmentService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        service.setPackageOrderFulfillmentService(packageOrderFulfillmentService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 8, 24, 19, 50, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT20260824175222624S7222A",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "PART_REFUNDED",
                "WECHAT",
                "WECHAT",
                "L3",
                1L,
                0L,
                0L,
                0L,
                1L,
                "quote-1",
                "",
                "[]",
                "PAY20260824175222624",
                "REFUNDED",
                "PART_REFUNDED",
                "张信云",
                "15366055126",
                "",
                "{\"productType\":\"package\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐",
                "package",
                "brand",
                1L,
                1,
                1L,
                "{\"productType\":\"package\"}"
        );
        when(lifecycleMapper.findOrderForUpdate("TKT20260824175222624S7222A")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT20260824175222624S7222A")).thenReturn(List.of(item));
        when(lifecycleMapper.sumSuccessfulRefundAmountCent("TKT20260824175222624S7222A")).thenReturn(1L);
        when(packageOrderFulfillmentService.packageItemNos("TKT20260824175222624S7222A"))
                .thenReturn(Set.of("PKG_ITEM_TICKET_2", "PKG_ITEM_DINING_1"));
        when(packageOrderFulfillmentService.validatePackageRefundItems(eq("TKT20260824175222624S7222A"), any(), eq(true)))
                .thenReturn(Map.of("PKG_ITEM_DINING_1", 1));
        when(packageOrderFulfillmentService.coversAllUnusedItems(eq("TKT20260824175222624S7222A"), any()))
                .thenReturn(false);
        when(packageOrderFulfillmentService.includesZhiyoubaoTicketItem(eq("TKT20260824175222624S7222A"), any()))
                .thenReturn(false);
        when(packageOrderFulfillmentService.suggestedRefundAmountCent(eq("TKT20260824175222624S7222A"), any(), eq(0L)))
                .thenReturn(0L);

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "TKT20260824175222624S7222A",
                new OrderRefundRequest(
                        0L,
                        List.of("PKG_ITEM_DINING_1"),
                        "继续退剩余餐饮",
                        List.of(new OrderRefundItemRequest("PKG_ITEM_DINING_1", 1))
                ),
                "ADMIN",
                "admin-config"
        );

        assertThat(response.status()).isEqualTo("PART_REFUNDED");
        verify(payClient, never()).refund(any());
        verify(packageOrderFulfillmentService).markItemsStatus(
                eq("TKT20260824175222624S7222A"),
                eq(Set.of("PKG_ITEM_DINING_1")),
                eq("REFUNDED")
        );
    }

    @Test
    void refundShouldCloseOnlyOneFulfillmentWhenPartialQuantitySelected() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 30, 11, 20, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "PROD-1",
                "TICKET",
                "乐园门票",
                "ticket",
                "brand",
                6800L,
                2,
                13600L,
                "{\"visitDate\":\"2026-07-30\",\"zhiyoubaoGoodsCode\":\"PST20141126001196\"}"
        );
        OrderLifecycleMapper.FulfillmentRow firstTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1-1",
                "TKT202606220001-LINE-1-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1-1\",\"totalNum\":\"1\",\"usedNum\":\"0\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow secondTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-2",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-LINE-1-2",
                "TKT202606220001-LINE-1-2",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-LINE-1-2\",\"totalNum\":\"1\",\"usedNum\":\"0\"}}",
                null
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(firstTicket, secondTicket));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(firstTicket, secondTicket));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                "<PWBResponse><returnNum>0</returnNum></PWBResponse>",
                Map.of("returnNum", "0")
        ));
        when(thirdPartyService.returnZhiyoubaoTicket(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RETREAT-QTY-001")
        ));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PAY-REFUND-QTY-001",
                "status", "SUCCESS"
        )));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(
                        null,
                        List.of(),
                        "只退 1/2 张",
                        List.of(new OrderRefundItemRequest("LINE-1", 1))
                ),
                "ADMIN",
                "admin-config"
        );

        assertThat(response.status()).isEqualTo("PART_REFUNDED");
        verify(lifecycleMapper, times(1)).updateFulfillmentFromCallback(
                any(String.class),
                eq("REFUNDED"),
                any(),
                any(String.class),
                eq(null)
        );
        verify(thirdPartyService).returnZhiyoubaoTicket(argThat(request -> request.returnNum() == 1));
    }

    @Test
    void createRefundApplicationShouldPreferVendorOrderNoOverNumericVoucherCode() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 24, 12, 51, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = zhiyoubaoTicketItem(
                "1",
                "HKP-PKG-SUMMER-PC-SAME",
                "当日暑期亲子票(1日升级2日)",
                "combo",
                "PFT202511271135969"
        );
        String subOrderCode = "TKT202606220001-1";
        String numericVoucherCode = "20260724101700721993";
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-NUMERIC-VOUCHER",
                "TKT202606220001",
                "1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                subOrderCode,
                numericVoucherCode,
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"voucherCode\":\"" + numericVoucherCode
                        + "\",\"ticketCode\":\"" + numericVoucherCode + "\",\"usedNum\":\"0\",\"totalNum\":\"1\"}}",
                null
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(fulfillment));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                "<PWBResponse><returnNum>0</returnNum><alreadyCheckNum>0</alreadyCheckNum></PWBResponse>",
                Map.of("returnNum", "0", "alreadyCheckNum", "0")
        ));
        when(thirdPartyService.returnZhiyoubaoTicket(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RETREAT-VENDOR-ORDER-NO")
        ));

        OrderOperationResponse response = service.createRefundApplication(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, List.of(), "小程序申请退款"),
                "mini-program-order-refund"
        );

        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
        verify(thirdPartyService).returnZhiyoubaoTicket(argThat(request ->
                subOrderCode.equals(request.orderCode()) && request.returnNum() == 1
        ));
        verify(thirdPartyService, never()).returnZhiyoubaoTicket(argThat(request ->
                numericVoucherCode.equals(request.orderCode())
        ));
    }

    @Test
    void createRefundApplicationShouldRemainPendingWhenZhiyoubaoReturnFails() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                payClient,
                thirdPartyService
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 15, 17, 16, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-TICKET-CHILD-001",
                "TICKET",
                "当日儿童票（1日升级2日）",
                "ticket",
                "HKP",
                47000L,
                1,
                47000L,
                "{\"visitDate\":\"2026-07-15\",\"zhiyoubaoGoodsCode\":\"PST20150615012784\"}"
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001"))
                .thenThrow(new IllegalStateException("智游宝暂不可用"));

        OrderOperationResponse response = service.createRefundApplication(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, List.of(), "小程序申请退款"),
                "mini-program-order-refund"
        );

        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
        verify(payClient, never()).refund(any());
        verify(thirdPartyService, never()).returnZhiyoubaoTicket(any());
        verify(lifecycleMapper, never()).insertThirdPartyCompensation(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any()
        );
    }

    @Test
    void refundShouldTreatZhiyoubaoAlreadyReturnedAsSuccess() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        OrderRefundPublisher refundPublisher = mock(OrderRefundPublisher.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        service.setOrderRefundPublisher(refundPublisher);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 23, 2, 50, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "PROD-1",
                "TICKET",
                "乐园门票",
                "ticket",
                "brand",
                1L,
                2,
                2L,
                "{\"visitDate\":\"2026-06-24\",\"zhiyoubaoGoodsCode\":\"PST20141126001196\"}"
        );
        OrderLifecycleMapper.FulfillmentRow firstTicket = zhiyoubaoFulfillment(
                "FF-1",
                "TKT202606220001-LINE-1-1",
                "TKT202606220001",
                1
        );
        OrderLifecycleMapper.FulfillmentRow secondTicket = zhiyoubaoFulfillment(
                "FF-2",
                "TKT202606220001-LINE-1-2",
                "TKT202606220001",
                2
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(firstTicket, secondTicket));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(firstTicket, secondTicket));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                """
                        <PWBResponse>
                          <orderResponse>
                            <scenicOrders>
                              <scenicOrder><scenicThirdCode>TKT202606220001-LINE-1-1</scenicThirdCode><returnNum>1</returnNum></scenicOrder>
                              <scenicOrder><scenicThirdCode>TKT202606220001-LINE-1-2</scenicThirdCode><returnNum>1</returnNum></scenicOrder>
                            </scenicOrders>
                          </orderResponse>
                        </PWBResponse>
                        """,
                Map.of()
        ));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PAY-REFUND-001",
                "status", "SUCCESS"
        )));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, List.of(), "用户申请")
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(thirdPartyService).queryZhiyoubaoOrder("TKT202606220001");
        verify(thirdPartyService, never()).batchReturnZhiyoubaoTickets(any());
        verify(thirdPartyService, never()).returnZhiyoubaoTicket(any());
        verify(lifecycleMapper, times(2)).updateFulfillmentFromCallback(
                any(String.class),
                eq("REFUNDED"),
                any(String.class),
                any(String.class),
                eq(null)
        );
        verify(refundPublisher).publishRefundSucceeded(argThat((OrderRefundSucceededMessage message) ->
                "TKT202606220001".equals(message.orderNo())
                        && "RF".equals(message.refundNo().substring(0, 2))
                        && message.refundAmountCent() == 13600L
                        && message.orderPayableAmountCent() == 13600L
                        && "REFUNDED".equals(message.refundStatus())
        ));
    }

    @Test
    void returnedTicketAdminApplicationShouldAllowSelectedQuantityWithoutRefundingMoney() {
        ReturnedTicketRefundFixture fixture = returnedTicketRefundFixture(true, "NONE", "{}");

        OrderOperationResponse response = fixture.service().createRefundApplication(
                "external-user-1", "TKT202606220001", returnedTicketRefundRequest(1), "admin-manual-refund-HKP"
        );

        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
        verify(fixture.lifecycleMapper()).insertAftersaleApplication(
                any(), eq("TKT202606220001"), eq("ticket"), eq("refund"), eq("pendingReview"),
                argThat(payload -> payload.contains("\"quantity\":1")), eq("admin"), any()
        );
        verify(fixture.payClient(), never()).refund(any());
        verify(fixture.thirdPartyService(), never()).returnZhiyoubaoTicket(any());
        verify(fixture.thirdPartyService(), never()).batchReturnZhiyoubaoTickets(any());
        verify(fixture.lifecycleMapper(), never()).updateStatus(any(), any(), any(), any(), any(), any());
    }

    @Test
    void returnedTicketAdminLineSelectionShouldResolveOriginalQuantity() {
        ReturnedTicketRefundFixture fixture = returnedTicketRefundFixture(true, "NONE", "{}");
        OrderOperationResponse response = fixture.service().createRefundApplication(
                "external-user-1", "TKT202606220001",
                new OrderRefundRequest(null, List.of("LINE-1"), "HKP returned ticket whole line refund"),
                "admin-manual-refund-HKP"
        );

        assertThat(response.status()).isEqualTo("PENDING_REVIEW");
        verify(fixture.lifecycleMapper()).insertAftersaleApplication(
                any(), eq("TKT202606220001"), eq("ticket"), eq("refund"), eq("pendingReview"),
                argThat(payload -> payload.contains("\"quantity\":1")), eq("admin"), any()
        );
        verify(fixture.payClient(), never()).refund(any());
    }

    @Test
    void returnedTicketAdminExecutionShouldCheckEligibilityAndSkipDuplicateVendorReturn() {
        ReturnedTicketRefundFixture fixture = returnedTicketRefundFixture(true, "NONE", "{}");
        when(fixture.payClient().refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "HKP-PAY-RETURNED-TICKET-REFUND", "status", "SUCCESS"
        )));

        OrderOperationResponse response = fixture.service().refund(
                "external-user-1", "TKT202606220001", returnedTicketRefundRequest(1), "ADMIN", "HKP-admin"
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(fixture.lifecycleMapper()).isFullyReturnedZhiyoubaoOrderAwaitingMoney("TKT202606220001");
        verify(fixture.payClient()).refund(any());
        verify(fixture.thirdPartyService()).queryZhiyoubaoOrder("TKT202606220001");
        verify(fixture.thirdPartyService(), never()).returnZhiyoubaoTicket(any());
        verify(fixture.thirdPartyService(), never()).batchReturnZhiyoubaoTickets(any());
        verify(fixture.lifecycleMapper()).insertRefund(
                any(), eq("TKT202606220001"), eq("PAY202606220001"), eq("TICKET"), eq(13600L),
                eq("PROCESSING"), any(), any(), argThat(payload -> payload.contains("ALREADY_RETURNED"))
        );
    }

    @Test
    void returnedTicketAdminApplicationAndExecutionShouldRejectExcessQuantity() {
        ReturnedTicketRefundFixture fixture = returnedTicketRefundFixture(true, "NONE", "{}");
        for (int quantity : List.of(2, Integer.MAX_VALUE)) {
            assertThatThrownBy(() -> fixture.service().createRefundApplication(
                    "external-user-1", "TKT202606220001", returnedTicketRefundRequest(quantity), "admin-manual-refund-HKP"
            )).isInstanceOf(BizException.class).hasMessageContaining("退款数量超过可退数量");
            assertThatThrownBy(() -> fixture.service().refund(
                    "external-user-1", "TKT202606220001", returnedTicketRefundRequest(quantity), "ADMIN", "HKP-admin"
            )).isInstanceOf(BizException.class).hasMessageContaining("退款数量超过可退数量");
        }
        verify(fixture.payClient(), never()).refund(any());
        verify(fixture.lifecycleMapper(), never()).insertAftersaleApplication(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void returnedTicketUserApplicationAndExecutionShouldRemainBlocked() {
        ReturnedTicketRefundFixture fixture = returnedTicketRefundFixture(true, "NONE", "{}");

        assertThatThrownBy(() -> fixture.service().createRefundApplication(
                "external-user-1", "TKT202606220001", returnedTicketRefundRequest(1), "mini-program-order-refund"
        )).isInstanceOf(BizException.class).hasMessageContaining("无可退数量");
        assertThatThrownBy(() -> fixture.service().refund(
                "external-user-1", "TKT202606220001", returnedTicketRefundRequest(1)
        )).isInstanceOf(BizException.class).hasMessageContaining("无可退数量");
        verify(fixture.lifecycleMapper(), never()).isFullyReturnedZhiyoubaoOrderAwaitingMoney(any());
        verify(fixture.payClient(), never()).refund(any());
    }

    @Test
    void returnedTicketWholeOrderSelectionShouldNotBypassUserEligibility() {
        ReturnedTicketRefundFixture fixture = returnedTicketRefundFixture(true, "NONE", "{}");
        OrderRefundRequest wholeOrder = new OrderRefundRequest(null, List.of(), "HKP whole order refund");

        assertThatThrownBy(() -> fixture.service().createRefundApplication(
                "external-user-1", "TKT202606220001", wholeOrder, "mini-program-order-refund"
        )).isInstanceOf(BizException.class).hasMessageContaining("无可退数量");
        assertThatThrownBy(() -> fixture.service().refund("external-user-1", "TKT202606220001", wholeOrder))
                .isInstanceOf(BizException.class).hasMessageContaining("无可退数量");
        verify(fixture.payClient(), never()).refund(any());
    }

    @Test
    void returnedTicketAdminShouldNotReopenWhenEligibilityQueryRejectsRefundLedgersOrAssets() {
        // SQL 同时检查资金退款、套餐、年卡和履约覆盖；任一不符合时两条入口均不能补退。
        ReturnedTicketRefundFixture fixture = returnedTicketRefundFixture(false, "NONE", "{}");

        assertThatThrownBy(() -> fixture.service().createRefundApplication(
                "external-user-1", "TKT202606220001", returnedTicketRefundRequest(1), "admin-manual-refund-HKP"
        )).isInstanceOf(BizException.class).hasMessageContaining("无可退数量");
        assertThatThrownBy(() -> fixture.service().refund(
                "external-user-1", "TKT202606220001", returnedTicketRefundRequest(1), "ADMIN", "HKP-admin"
        )).isInstanceOf(BizException.class).hasMessageContaining("无可退数量");
        verify(fixture.payClient(), never()).refund(any());
    }

    @Test
    void returnedTicketAdminShouldRejectProcessingAndUnknownRefundStates() {
        for (String status : List.of("PROCESSING", "REFUNDED", "PART_REFUNDED", "HKP_UNKNOWN_STATE")) {
            ReturnedTicketRefundFixture fixture = returnedTicketRefundFixture(false, status, "{}");

            assertThatThrownBy(() -> fixture.service().createRefundApplication(
                    "external-user-1", "TKT202606220001", returnedTicketRefundRequest(1), "admin-manual-refund-HKP"
            )).isInstanceOf(BizException.class);
            assertThatThrownBy(() -> fixture.service().refund(
                    "external-user-1", "TKT202606220001", returnedTicketRefundRequest(1), "ADMIN", "HKP-admin"
            )).isInstanceOf(BizException.class);
            verify(fixture.payClient(), never()).refund(any());
        }
    }

    @Test
    void returnedTicketAdminShouldNeverTreatLocalFastPassAsVendorCatchUp() {
        ReturnedTicketRefundFixture fixture = returnedTicketRefundFixture(false, "NONE",
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\"}");

        assertThatThrownBy(() -> fixture.service().refund(
                "external-user-1", "TKT202606220001", returnedTicketRefundRequest(1), "ADMIN", "HKP-admin"
        )).isInstanceOf(BizException.class).hasMessageContaining("无可退数量");
        verify(fixture.payClient(), never()).refund(any());
    }

    private OrderRefundRequest returnedTicketRefundRequest(int quantity) {
        return new OrderRefundRequest(null, List.of("LINE-1"), "HKP returned ticket refund",
                List.of(new OrderRefundItemRequest("LINE-1", quantity)));
    }

    private ReturnedTicketRefundFixture returnedTicketRefundFixture(boolean eligible, String refundStatus, String attributes) {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, mock(OrderPromotionClient.class), payClient, thirdPartyService);
        OffsetDateTime now = OffsetDateTime.of(2026, 10, 4, 14, 9, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "REFUNDED", refundStatus, now);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1", "HKP-TICKET-RETURNED-001", "TICKET", "HKP 已退票门票", "ticket", "HKP",
                13600L, 1, 13600L, attributes
        );
        OrderLifecycleMapper.FulfillmentRow ticket = new OrderLifecycleMapper.FulfillmentRow(
                "HKP-FF-RETURNED-001", "TKT202606220001", "LINE-1", "TICKET", "TICKET_CODE", "REFUNDED",
                "ZHIYOUBAO", "HKP-ZYB-RETURNED-001", "HKP-VOUCHER-RETURNED-001", "{}", null
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null)).thenReturn(List.of(ticket));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO")).thenReturn(List.of(ticket));
        when(lifecycleMapper.isFullyReturnedZhiyoubaoOrderAwaitingMoney("TKT202606220001")).thenReturn(eligible);
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder", "0", "成功", "", Map.of("quantity", "1", "returnNum", "1", "alreadyCheckNum", "0")
        ));
        return new ReturnedTicketRefundFixture(service, lifecycleMapper, payClient, thirdPartyService);
    }

    private record ReturnedTicketRefundFixture(
            UnifiedOrderService service,
            OrderLifecycleMapper lifecycleMapper,
            OrderPayClient payClient,
            OrderThirdPartyService thirdPartyService
    ) {}

    @Test
    void refundShouldPreferZhiyoubaoSubOrderCodeWhenPayloadOrderCodeIsParent() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 24, 16, 29, 30, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "PROD-1",
                "TICKET",
                "乐园门票",
                "ticket",
                "brand",
                1L,
                1,
                1L,
                "{\"visitDate\":\"2026-06-25\",\"zhiyoubaoGoodsCode\":\"PST20141126001196\"}"
        );
        OrderLifecycleMapper.FulfillmentRow ticket = zhiyoubaoFulfillment(
                "FF-1",
                "TKT202606220001-1",
                "TKT202606220001",
                1
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(ticket));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(ticket));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                "<PWBResponse><returnNum>0</returnNum></PWBResponse>",
                Map.of("orderCode", "20260624104108562945", "scenicThirdCode", "TKT202606220001-1")
        ));
        when(thirdPartyService.returnZhiyoubaoTicket(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RETREAT-002")
        ));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PAY-REFUND-002",
                "status", "SUCCESS"
        )));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, List.of(), "用户申请")
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(thirdPartyService).returnZhiyoubaoTicket(argThat(request ->
                request.orderCode().equals("TKT202606220001-1") && request.returnNum() == 1
        ));
        verify(thirdPartyService, never()).batchReturnZhiyoubaoTickets(any());
    }

    @Test
    void adminRefundShouldIgnoreZhiyoubaoFailureAndUsePaymentAsFinalResult() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 11, 16, 43, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-TICKET-NIGHT-001",
                "TICKET",
                "夜公园票",
                "ticket",
                "HKP",
                18000L,
                1,
                18000L,
                "{\"visitDate\":\"2026-07-11\",\"zhiyoubaoGoodsCode\":\"PST20150615012784\"}"
        );
        OrderLifecycleMapper.FulfillmentRow ticket = zhiyoubaoFulfillment(
                "FF-HKP-NIGHT-001",
                "TKT202606220001-1",
                "TKT202606220001",
                1
        );
        ZhiyoubaoGatewayResponse queryResponse = new ZhiyoubaoGatewayResponse(
                "queryOrder",
                "0",
                "成功",
                "<PWBResponse><quantity>1</quantity><alreadyCheckNum>1</alreadyCheckNum><returnNum>0</returnNum></PWBResponse>",
                Map.of(
                        "quantity", "1",
                        "alreadyCheckNum", "1",
                        "returnNum", "0",
                        "scenicThirdCode", "TKT202606220001-1"
                )
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(ticket));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(ticket));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(queryResponse);
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR20260711170000HKP001",
                "status", "SUCCESS"
        )));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));
        OrderOperationResponse response = service.refund(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, List.of(), "后台审核退款"),
                "ADMIN",
                "当前用户"
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        assertThat(response.message()).isEqualTo("退款已处理");
        assertThat(response.data())
                .doesNotContainKeys("thirdpartyCompensationRequired", "thirdpartyRefundWarning", "warnings");
        @SuppressWarnings("unchecked")
        Map<String, Object> thirdpartyResult = (Map<String, Object>) response.data().get("thirdparty");
        assertThat(thirdpartyResult)
                .containsEntry("status", "IGNORED")
                .containsEntry("ignored", true)
                .containsEntry("refundSource", "ADMIN")
                .containsEntry("refundSourceDisplay", "后台退单");
        verify(payClient).refund(any());
        verify(thirdPartyService, never()).returnZhiyoubaoTicket(any());
        verify(lifecycleMapper).updateRefund(
                any(String.class),
                eq("SUCCESS"),
                eq("PFR20260711170000HKP001"),
                any(String.class),
                eq(null)
        );
        verify(lifecycleMapper).updateStatus(
                eq("TKT202606220001"),
                eq(List.of("WAIT_USE")),
                eq("REFUNDED"),
                eq("REFUNDED"),
                eq("REFUNDED"),
                eq(null)
        );
        // 智游宝退票被忽略/失败时，不把履约行误标为 REFUNDED
        verify(lifecycleMapper, never()).updateFulfillmentFromCallback(
                eq("FF-HKP-NIGHT-001"),
                eq("REFUNDED"),
                any(String.class),
                any(),
                any()
        );
        verify(lifecycleMapper, never()).updateTicketInstanceRefunded(any(String.class), any(String.class), any());
    }

    @Test
    void userRefundShouldRejectWhenZhiyoubaoAlreadyVerified() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 11, 18, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-TICKET-NIGHT-001",
                "TICKET",
                "夜公园票",
                "ticket",
                "HKP",
                18000L,
                1,
                18000L,
                "{\"visitDate\":\"2026-07-11\",\"zhiyoubaoGoodsCode\":\"PST20150615012784\"}"
        );
        OrderLifecycleMapper.FulfillmentRow ticket = zhiyoubaoFulfillment(
                "FF-HKP-NIGHT-USER-001",
                "TKT202606220001-1",
                "TKT202606220001",
                1
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(ticket));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(new ZhiyoubaoGatewayResponse(
                "QUERY_ORDER_RES",
                "0",
                "成功",
                "<PWBResponse><quantity>1</quantity><alreadyCheckNum>1</alreadyCheckNum><returnNum>0</returnNum></PWBResponse>",
                Map.of("quantity", "1", "alreadyCheckNum", "1", "returnNum", "0")
        ));

        assertThatThrownBy(() -> service.refund(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, List.of(), "小程序申请退款")
        )).isInstanceOfSatisfying(BizException.class, exception -> {
            assertThat(exception.code()).isEqualTo("ORDER_ZHIYOUBAO_ALREADY_VERIFIED");
            assertThat(exception.getMessage()).contains("已核销").contains("不允许退款");
        });

        verify(payClient, never()).refund(any());
        verify(thirdPartyService, never()).returnZhiyoubaoTicket(any());
        verify(lifecycleMapper, never()).insertThirdPartyCompensation(
                any(), any(), any(), any(), any(), any(), any(), any(), any(), any()
        );
    }

    @Test
    void refundShouldFallbackSingleReturnEachZhiyoubaoVoucherWhenBatchRejected() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 23, 2, 50, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "PROD-1",
                "TICKET",
                "乐园门票",
                "ticket",
                "brand",
                1L,
                2,
                2L,
                "{\"visitDate\":\"2026-06-24\",\"zhiyoubaoGoodsCode\":\"PST20141126001196\"}"
        );
        OrderLifecycleMapper.FulfillmentRow firstTicket = zhiyoubaoFulfillment(
                "FF-1",
                "TKT202606220001-LINE-1-1",
                1
        );
        OrderLifecycleMapper.FulfillmentRow secondTicket = zhiyoubaoFulfillment(
                "FF-2",
                "TKT202606220001-LINE-1-2",
                2
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(firstTicket, secondTicket));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(firstTicket, secondTicket));
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001")).thenReturn(new ZhiyoubaoGatewayResponse(
                "QUERY_ORDER_RES",
                "0",
                "成功",
                "<PWBResponse><quantity>2</quantity><alreadyCheckNum>0</alreadyCheckNum><returnNum>0</returnNum></PWBResponse>",
                Map.of("quantity", "2", "alreadyCheckNum", "0", "returnNum", "0")
        ));
        when(thirdPartyService.batchReturnZhiyoubaoTickets(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "1015",
                "其他错误",
                "",
                Map.of()
        ));
        when(thirdPartyService.returnZhiyoubaoTicket(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "returnTicket",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RETREAT-001")
        ));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PAY-REFUND-001",
                "status", "SUCCESS"
        )));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, List.of(), "用户申请")
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(thirdPartyService).batchReturnZhiyoubaoTickets(argThat(request ->
                request.size() == 2
                        && request.get(0).orderCode().equals("TKT202606220001-LINE-1-1")
                        && request.get(0).returnNum() == 1
                        && request.get(1).orderCode().equals("TKT202606220001-LINE-1-2")
                        && request.get(1).returnNum() == 1
        ));
        verify(thirdPartyService, times(2)).returnZhiyoubaoTicket(argThat(request ->
                request.returnNum() == 1
                        && List.of("TKT202606220001-LINE-1-1", "TKT202606220001-LINE-1-2")
                        .contains(request.orderCode())
        ));
        verify(lifecycleMapper, times(2)).updateFulfillmentFromCallback(
                any(String.class),
                eq("REFUNDED"),
                any(String.class),
                any(String.class),
                eq(null)
        );
    }

    @Test
    void handlePaymentPaidShouldFallbackCertificateNoFromMemberProfileForHotelPackageChildTicket() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 6, 22, 18, 12, 19, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT20260622181219480269A3",
                "ob7513fb5vN_2SF-bngc9tYyuG7Y",
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "ob7513fb5vN_2SF-bngc9tYyuG7Y",
                "TICKET",
                "PAID",
                "WECHAT",
                "MINI_PROGRAM",
                "L4",
                0L,
                0L,
                0L,
                0L,
                0L,
                "QUOTE20260622180431A1",
                "",
                "[]",
                "BYPASS_HOTELPKG20260622181219B7DC0888",
                "NONE",
                "NONE",
                "张信云",
                "13451896732",
                "",
                "{\"sourceSceneType\":\"HOTEL\",\"sourceOrderNo\":\"HTL202606221804311C8D486C\"}",
                paidAt,
                paidAt.minusMinutes(8),
                paidAt
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "10033",
                "TICKET",
                "花园套房乐园套票-成人票",
                "ticket",
                "brand",
                0L,
                1,
                0L,
                "{\"visitDate\":\"2026-06-22\",\"productCode\":\"10033\",\"skuId\":\"10033_standard\",\"skuName\":\"标准成人票\",\"zhiyoubaoGoodsCode\":\"PST20141126001196\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("TKT20260622181219480269A3")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(
                eq("TKT20260622181219480269A3"),
                eq("BYPASS_HOTELPKG20260622181219B7DC0888"),
                eq("WECHAT"),
                eq(paidAt)
        )).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT20260622181219480269A3")).thenReturn(List.of(item));
        when(lifecycleMapper.findMemberCertificateNo("ob7513fb5vN_2SF-bngc9tYyuG7Y", "13451896732"))
                .thenReturn("310123199001015678");
        when(thirdPartyService.sendZhiyoubaoCode(argThat(request ->
                "310123199001015678".equals(request.certificateNo())
        ))).thenReturn(new ZhiyoubaoGatewayResponse(
                "sendCode",
                "0",
                "success",
                "",
                Map.of("voucherCode", "ZTB-HOTELPKG-001", "orderCode", "TKT20260622181219480269A3", "subOrderCode", "LINE-1")
        ));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "BYPASS_HOTELPKG20260622181219B7DC0888",
                "TKT20260622181219480269A3",
                "WECHAT",
                "CHANNEL-TRADE-HOTELPKG-1",
                0L,
                paidAt,
                Map.of()
        ));

        verify(lifecycleMapper).findMemberCertificateNo("ob7513fb5vN_2SF-bngc9tYyuG7Y", "13451896732");
        verify(thirdPartyService).sendZhiyoubaoCode(argThat(request ->
                "310123199001015678".equals(request.certificateNo())
        ));
        verify(lifecycleMapper).insertFulfillment(
                any(String.class),
                eq("TKT20260622181219480269A3"),
                eq("LINE-1"),
                eq("TICKET"),
                eq("TICKET_CODE"),
                eq("PROCESSING"),
                eq("ZHIYOUBAO"),
                eq("TKT20260622181219480269A3-LINE-1"),
                eq(null),
                any(String.class),
                eq(null)
        );
    }

    @Test
    void handlePaymentPaidShouldRefundReturnCouponsWhenTicketIssueFailsAfterPromotionConfirmed() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = new UnifiedOrderService(
                mock(OrderCatalogMapper.class),
                lifecycleMapper,
                promotionClient,
                payClient,
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK"
        );
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 6, 22, 13, 15, 26, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT202606221259444A3BD06F",
                "ob7513ehZvREFvnwKYzabnc3168k",
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "ob7513ehZvREFvnwKYzabnc3168k",
                "TICKET",
                "PAYING",
                "WECHAT",
                "WECHAT",
                "L1",
                1L,
                0L,
                0L,
                0L,
                1L,
                "QUOTE20260622125944541969a264",
                "PROMO20260622125944a627dbbf88",
                "[\"CP2026062212000001\"]",
                "PAY202606221315081a711578090e",
                "LOCKED",
                "NONE",
                "张三",
                "13800000000",
                "",
                "{\"idCard\":\"310123199001015678\"}",
                paidAt.minusMinutes(1),
                paidAt.minusMinutes(16),
                paidAt.minusMinutes(1)
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "11150",
                "TICKET",
                "六月当日成人票（2026）",
                "ticket",
                "brand",
                1L,
                1,
                1L,
                "{\"visitDate\":\"2026-06-22\",\"zhiyoubaoGoodsCode\":\"PST20141126001196\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606221259444A3BD06F")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(
                eq("TKT202606221259444A3BD06F"),
                eq("PAY202606221315081a711578090e"),
                eq("WECHAT"),
                eq(paidAt)
        )).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT202606221259444A3BD06F")).thenReturn(List.of(item));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of()));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 1)));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PR202606220001",
                "refundStatus", "SUCCESS"
        )));
        when(thirdPartyService.sendZhiyoubaoCode(any()))
                .thenThrow(new BizException("ORDER_ZHIYOUBAO_ISSUE_FAILED", "智游宝出票失败"));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY202606221315081a711578090e",
                "TKT202606221259444A3BD06F",
                "WECHAT",
                "CHANNEL-TRADE-1",
                1L,
                paidAt,
                Map.of()
        ));

        verify(promotionClient).confirm(any());
        verify(thirdPartyService).sendChuanglanTicketIssueFailedSms(argThat(
                (ChuanglanTicketIssueFailedSmsRequest request) ->
                        "TKT202606221259444A3BD06F".equals(request.businessOrderNo())
                                && "13800000000".equals(request.phoneNumber())
                                && "TKT202606221259444A3BD06F".equals(request.templateParams().get("param1"))
        ));
        verify(promotionClient).refundReturnCoupons(any());
        verify(promotionClient, never()).release(any());
    }

    @Test
    void handlePaymentPaidShouldCompleteRefundWhenIssueFailurePayRefundBecomesSuccessAfterProcessing() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = new UnifiedOrderService(
                mock(OrderCatalogMapper.class),
                lifecycleMapper,
                promotionClient,
                payClient,
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK"
        );
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 21, 11, 30, 48, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("PAYING", "NOT_STARTED", "NONE", paidAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-PKG-SUMMER-FAM-SAME",
                "TICKET",
                "当日暑期家庭票(1日升级2日)",
                "ticket",
                "brand",
                13600L,
                1,
                13600L,
                "{\"visitDate\":\"2026-07-21\",\"productType\":\"combo\",\"zhiyoubaoGoodsCode\":\"PFT202605201166740\"}"
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(eq("TKT202606220001"), any(), any(), any())).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of()));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR-PROCESSING-1",
                "refundStatus", "PROCESSING",
                "refundNo", "RF-PROCESSING-1"
        )));
        when(payClient.queryRefund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR-PROCESSING-1",
                "refundStatus", "SUCCESS",
                "refundNo", "RF-PROCESSING-1"
        )));
        when(thirdPartyService.sendZhiyoubaoCode(any()))
                .thenReturn(new ZhiyoubaoGatewayResponse("sendCode", "6", "游玩人证件信息不能为空", "", Map.of()));

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY202606220001",
                "TKT202606220001",
                "WECHAT",
                "CHANNEL-1",
                13600L,
                paidAt,
                Map.of()
        ));

        verify(payClient).queryRefund(any());
        verify(lifecycleMapper).updateStatus(
                eq("TKT202606220001"),
                any(),
                eq("REFUNDED"),
                eq("FAILED"),
                eq("REFUNDED"),
                eq(null)
        );
        verify(thirdPartyService).sendChuanglanTicketIssueFailedSms(any());
    }

    @Test
    void handlePaymentPaidShouldRefundMixedTicketOrderWhenZhiyoubaoFailsAfterLocalFulfillment() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 7, 1, 19, 45, 53, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT2026070119454670285222J",
                "ob7513fb5vN_2SF-bngc9tYyuG7Y",
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "ob7513fb5vN_2SF-bngc9tYyuG7Y",
                "TICKET",
                "PAYING",
                "WECHAT",
                "MINI_PROGRAM",
                "L1",
                132100L,
                0L,
                100L,
                0L,
                132000L,
                "QUOTE20260701194546",
                "PROMO20260701194546",
                "[\"CP3MWGQRRAPPGYG4RQJQR8UM\"]",
                "PAY20260701194546cf7bc70a4476",
                "LOCKED",
                "NONE",
                "张三",
                "13800000000",
                "",
                "{\"idCard\":\"310123199001015678\"}",
                paidAt.minusSeconds(1),
                paidAt.minusSeconds(8),
                paidAt.minusSeconds(1)
        );
        OrderLifecycleMapper.OrderItemRow localFastPass = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "TICKET_FAST_PASS_SIGHTSEEING_TRAIN",
                "TICKET",
                "欢乐漂流快速通",
                "fastPass",
                "brand",
                4800L,
                1,
                4800L,
                "{\"visitDate\":\"2026-07-03\",\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"fastPass\"}"
        );
        OrderLifecycleMapper.OrderItemRow zhiyoubaoTicket = new OrderLifecycleMapper.OrderItemRow(
                "2",
                "11156",
                "TICKET",
                "【夏日特辑】暑期夜公园畅玩",
                "ticket",
                "brand",
                9900L,
                1,
                9900L,
                "{\"visitDate\":\"2026-07-03\",\"productType\":\"night\",\"zhiyoubaoGoodsCode\":\"PST20141126001196\"}"
        );

        when(lifecycleMapper.findOrderForUpdate("TKT2026070119454670285222J")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(
                eq("TKT2026070119454670285222J"),
                eq("PAY20260701194546cf7bc70a4476"),
                eq("WECHAT"),
                eq(paidAt)
        )).thenReturn(1);
        when(lifecycleMapper.findOrderItems("TKT2026070119454670285222J"))
                .thenReturn(List.of(localFastPass, zhiyoubaoTicket));
        when(promotionClient.confirm(any())).thenReturn(ApiResponse.ok(Map.of()));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 1)));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR2026070119455558cbee65e25b",
                "refundStatus", "PROCESSING"
        )));
        when(payClient.queryRefund(any(String.class))).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR2026070119455558cbee65e25b",
                "refundStatus", "SUCCESS"
        )));
        when(thirdPartyService.sendZhiyoubaoCode(any()))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "sendCode",
                        "6",
                        "无销售码价格或价格已禁用",
                        "",
                        Map.of("code", "6", "description", "无销售码价格或价格已禁用")
                ));
        when(lifecycleMapper.findFulfillments("TKT2026070119454670285222J", "TICKET", null))
                .thenReturn(List.of());

        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY20260701194546cf7bc70a4476",
                "TKT2026070119454670285222J",
                "WECHAT",
                "4200003126202607013352081015",
                132000L,
                paidAt,
                Map.of()
        ));

        verify(payClient).queryRefund(any(String.class));
        verify(lifecycleMapper).updateStatus(
                eq("TKT2026070119454670285222J"),
                eq(List.of("PAID", "FULFILLING", "WAIT_USE", "REFUNDING")),
                eq("REFUNDED"),
                eq("FAILED"),
                eq("REFUNDED"),
                eq(null)
        );
        verify(promotionClient).refundReturnCoupons(any());
        verify(thirdPartyService, never()).sendZhiyoubaoSms(any(String.class), any());
    }

    @Test
    void refundShouldRejectHotelPackageChildTicketOrder() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 22, 3, 40, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow childTicketOrder = new OrderLifecycleMapper.OrderRow(
                "TKT202606220888",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "WECHAT",
                "L3",
                16800L,
                0L,
                16800L,
                0L,
                0L,
                "quote-3",
                "promotion-3",
                "[]",
                "BYPASS_HTL202606220001",
                "WAIT_USE",
                "NONE",
                "张三",
                "13800000000",
                "",
                "{\"sourceSceneType\":\"HOTEL\",\"sourceOrderNo\":\"HTL202606220001\"}",
                now.minusMinutes(10),
                now.minusHours(1),
                now
        );
        when(lifecycleMapper.findOrderForUpdate("TKT202606220888")).thenReturn(childTicketOrder);

        assertThatThrownBy(() -> service.refund(
                "external-user-1",
                "TKT202606220888",
                new OrderRefundRequest(null, null, "测试退款")
        )).isInstanceOf(BizException.class)
                .hasMessageContaining("酒店套票门票请在酒店订单发起退款");
    }

    @Test
    void refundShouldReturnCouponWithoutPaymentRefundWhenZeroPayOrderBypassed() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                promotionClient,
                payClient,
                mock(OrderThirdPartyService.class)
        );
        String orderNo = "TKT202606281448256CCD2BF9";
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 28, 14, 50, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = zeroPayTicketOrderRow(orderNo, "WAIT_USE", "WAIT_USE", now.minusMinutes(1));
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "FASTPASS-001",
                "TICKET",
                "快速通",
                "fastPass",
                "brand",
                1L,
                1,
                1L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"visitDate\":\"2026-06-29\"}"
        );
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", null)).thenReturn(List.of());
        when(lifecycleMapper.findTicketInstancesByOrderNo(orderNo)).thenReturn(List.of());
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 1)));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                orderNo,
                new OrderRefundRequest(null, null, "券订单退款")
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        assertThat(response.data().get("refundAmountCent")).isEqualTo(0L);
        verify(payClient, never()).refund(any());
        verify(lifecycleMapper).insertRefund(
                any(String.class),
                eq(orderNo),
                eq("BYPASS_ZERO2026062814190000000000"),
                eq("TICKET"),
                eq(0L),
                eq("PROCESSING"),
                eq("券订单退款"),
                any(String.class),
                any(String.class)
        );
        verify(lifecycleMapper).updateStatus(
                eq(orderNo),
                eq(List.of("WAIT_USE")),
                eq("REFUNDED"),
                eq("REFUNDED"),
                eq("REFUNDED"),
                eq(null)
        );
        verify(promotionClient).refundReturnCoupons(argThat(payload ->
                orderNo.equals(payload.get("orderNo"))
                        && Long.valueOf(0L).equals(payload.get("refundAmountCent"))
                        && "券订单退款".equals(payload.get("reason"))
        ));
    }

    @Test
    void refundShouldIgnoreRequestedAmountWhenZeroPayOrderBypassed() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                promotionClient,
                payClient,
                mock(OrderThirdPartyService.class)
        );
        String orderNo = "TKT202606281907525649J222K";
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 28, 19, 8, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = zeroPayTicketOrderRow(
                orderNo,
                "WAIT_USE",
                "WAIT_USE",
                now.minusMinutes(1),
                "BYPASSZERO202606281907525649J2222"
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "FASTPASS-001",
                "TICKET",
                "快速通",
                "fastPass",
                "brand",
                1L,
                1,
                1L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"visitDate\":\"2026-06-29\"}"
        );
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", null)).thenReturn(List.of());
        when(lifecycleMapper.findTicketInstancesByOrderNo(orderNo)).thenReturn(List.of());
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 1)));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                orderNo,
                new OrderRefundRequest(100L, null, "小程序券订单退款")
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        assertThat(response.data().get("refundAmountCent")).isEqualTo(0L);
        verify(payClient, never()).refund(any());
        verify(lifecycleMapper).insertRefund(
                any(String.class),
                eq(orderNo),
                eq("BYPASSZERO202606281907525649J2222"),
                eq("TICKET"),
                eq(0L),
                eq("PROCESSING"),
                eq("小程序券订单退款"),
                any(String.class),
                any(String.class)
        );
        verify(promotionClient).refundReturnCoupons(argThat(payload ->
                orderNo.equals(payload.get("orderNo"))
                        && Long.valueOf(0L).equals(payload.get("refundAmountCent"))
                        && "小程序券订单退款".equals(payload.get("reason"))
        ));
    }

    @Test
    void refundShouldRejectAnnualCardForUserRefund() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 27, 19, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", now);
        OrderLifecycleMapper.OrderItemRow annualCardItem = annualCardOrderItem();

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(annualCardItem));

        assertThatThrownBy(() -> service.refund(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, null, "用户申请")
        )).isInstanceOf(BizException.class)
                .satisfies(exception -> assertThat(((BizException) exception).code())
                        .isEqualTo("ORDER_ANNUAL_CARD_REFUND_NOT_SUPPORTED"));
    }

    @Test
    void refundShouldAllowAnnualCardForAdminRefund() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime now = OffsetDateTime.of(2026, 6, 27, 19, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", now);
        OrderLifecycleMapper.OrderItemRow annualCardItem = annualCardOrderItem();
        OrderLifecycleMapper.FulfillmentRow annualCardFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ANNUAL-1",
                "TKT202606220001",
                "AC202606270001",
                "TICKET",
                "ANNUAL_CARD_ASSET",
                "WAIT_USE",
                "MEMBER",
                "AC202606270001",
                "AC202606270001",
                "{\"fields\":{\"cardNo\":\"AC202606270001\"}}",
                null
        );

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(annualCardItem));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(annualCardFulfillment));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PAY-REFUND-ANNUAL",
                "status", "SUCCESS"
        )));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, null, "后台售后审核"),
                "ADMIN",
                "admin-config"
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(thirdPartyService, never()).returnZhiyoubaoTicket(any());
        verify(thirdPartyService, never()).batchReturnZhiyoubaoTickets(any());
        verify(lifecycleMapper).updateAnnualCardsRefunded(eq("TKT202606220001"), eq("order-service"), any());
        verify(lifecycleMapper).insertStatusEvent(
                eq("TKT202606220001"),
                eq("REFUND"),
                eq("WAIT_USE"),
                eq("REFUNDED"),
                eq("ADMIN"),
                eq("admin-config"),
                any()
        );
    }

    @Test
    void refundShouldAllowAdminAnnualCardAfterZhiyoubaoTicketAlreadyReturned() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime now = OffsetDateTime.of(2026, 11, 7, 16, 40, 0, 0, ZoneOffset.ofHours(8));
        String orderNo = "TKT202611062155355369J222S";
        OrderLifecycleMapper.OrderRow row = ticketOrderRow(orderNo, "WAIT_USE", "REFUNDED", "NONE", now);
        OrderLifecycleMapper.OrderItemRow annualCardItem = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "11005",
                "TICKET",
                "2027特惠家庭三人年卡",
                "annualPass",
                "brand",
                13600L,
                1,
                13600L,
                "{\"fulfillmentType\":\"ANNUAL_CARD_ASSET\",\"productType\":\"annualPass\",\"categorySection\":\"annualPass\"}"
        );
        OrderLifecycleMapper.FulfillmentRow annualCardFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ANNUAL-1",
                orderNo,
                "1",
                "TICKET",
                "ANNUAL_CARD_ASSET",
                "WAIT_USE",
                "MEMBER",
                "HKPYP202611062156459849J2233",
                "HKPYP202611062156459849J2233",
                "{\"cardNo\":\"HKPYP202611062156459849J2233\",\"status\":\"PENDING_ACTIVATION\"}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow returnedTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-1",
                orderNo,
                "1",
                "TICKET",
                "TICKET_CODE",
                "REFUNDED",
                "ZHIYOUBAO",
                orderNo + "-1",
                orderNo + "-1",
                "{\"fields\":{\"status\":\"RETREAT_SUCCESS\",\"returnNum\":1}}",
                null
        );
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(annualCardItem));
        when(lifecycleMapper.findFulfillments(eq(orderNo), eq("TICKET"), nullable(String.class)))
                .thenAnswer(invocation -> "ZHIYOUBAO".equals(invocation.getArgument(2))
                        ? List.of(returnedTicket)
                        : List.of(annualCardFulfillment, returnedTicket));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "HKP-PAY-ANNUAL-RETURNED",
                "status", "SUCCESS"
        )));
        when(promotionClient.refundReturnCoupons(any())).thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                orderNo,
                new OrderRefundRequest(
                        13600L,
                        List.of("1"),
                        "买错卡，要买双人卡",
                        List.of(new OrderRefundItemRequest("1", 1))
                ),
                "ADMIN",
                "admin-config"
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        assertThat(response.data().get("refundAmountCent")).isEqualTo(13600L);
        verify(thirdPartyService, never()).returnZhiyoubaoTicket(any());
        verify(thirdPartyService, never()).batchReturnZhiyoubaoTickets(any());
        verify(thirdPartyService, never()).queryZhiyoubaoOrder(any());
        verify(lifecycleMapper).updateAnnualCardsRefunded(eq(orderNo), eq("order-service"), any());
        verify(payClient).refund(argThat(payload -> Long.valueOf(13600L).equals(payload.get("amountCent"))));
    }

    @Test
    void refundShouldRejectAdminAnnualCardWhenAssetAndZhiyoubaoTicketAlreadyReturned() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime now = OffsetDateTime.of(2026, 11, 7, 16, 40, 0, 0, ZoneOffset.ofHours(8));
        String orderNo = "TKT202611062155355369J222S";
        OrderLifecycleMapper.OrderRow row = ticketOrderRow(orderNo, "WAIT_USE", "REFUNDED", "NONE", now);
        OrderLifecycleMapper.OrderItemRow annualCardItem = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "11005",
                "TICKET",
                "2027特惠家庭三人年卡",
                "annualPass",
                "brand",
                99900L,
                1,
                99900L,
                "{\"fulfillmentType\":\"ANNUAL_CARD_ASSET\",\"productType\":\"annualPass\",\"categorySection\":\"annualPass\"}"
        );
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(annualCardItem));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", null)).thenReturn(List.of(
                new OrderLifecycleMapper.FulfillmentRow(
                        "FF-ANNUAL-1", orderNo, "1", "TICKET", "ANNUAL_CARD_ASSET", "REFUNDED",
                        "MEMBER", "HKPYP202611062156459849J2233", "HKPYP202611062156459849J2233", "{}", null
                ),
                new OrderLifecycleMapper.FulfillmentRow(
                        "FF-ZYB-1", orderNo, "1", "TICKET", "TICKET_CODE", "REFUNDED",
                        "ZHIYOUBAO", orderNo + "-1", orderNo + "-1", "{}", null
                )
        ));

        assertThatThrownBy(() -> service.refund(
                "external-user-1",
                orderNo,
                new OrderRefundRequest(99900L, List.of("1"), "重复审核", List.of(new OrderRefundItemRequest("1", 1))),
                "ADMIN",
                "admin-config"
        )).isInstanceOf(BizException.class).hasMessageContaining("无可退数量");
    }

    @Test
    void handlePaymentPaidShouldSkipHotelPackageTicketChildWhenSwitchDisabled() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, thirdPartyService, false);
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 6, 22, 18, 55, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "HTL20260622185500TEST01",
                "ob7513fb5vN_2SF-bngc9tYyuG7Y",
                "WECHAT",
                "wx72b9e08ce45d3e79",
                "ob7513fb5vN_2SF-bngc9tYyuG7Y",
                "HOTEL",
                "PAYING",
                "WECHAT",
                "MINI_PROGRAM",
                "L4",
                100L,
                0L,
                0L,
                0L,
                100L,
                "QUOTE20260622185500A1",
                "",
                "[]",
                "PAY20260622185500A1",
                "NONE",
                "NONE",
                "张信云",
                "13451896732",
                "",
                "{\"hotelName\":\"Hello Kitty Park 主题度假酒店\"}",
                null,
                paidAt.minusMinutes(10),
                paidAt.minusMinutes(1)
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-HOTEL-001",
                "HOTEL_ROOM",
                "Hello Kitty 花园套房",
                "room_kitty_suite",
                "HKP-HOTEL-001",
                100L,
                1,
                100L,
                "{\"hotelId\":\"HKP-HOTEL-001\",\"roomTypeId\":\"room_kitty_suite\",\"ratePlanId\":\"rate_suite_ticket_bundle\",\"benefitItems\":[{\"benefitType\":\"ticket\",\"productCode\":\"10033\",\"skuId\":\"10033_standard\"}]}"
        );

        when(lifecycleMapper.findOrderForUpdate("HTL20260622185500TEST01")).thenReturn(row, row);
        when(lifecycleMapper.updatePaid(
                eq("HTL20260622185500TEST01"),
                eq("PAY20260622185500A1"),
                eq("WECHAT"),
                eq(paidAt)
        )).thenReturn(1);
        when(lifecycleMapper.findOrderItems("HTL20260622185500TEST01")).thenReturn(List.of(item));
        service.handlePaymentPaid(new OrderPaymentPaidMessage(
                "PAY20260622185500A1",
                "HTL20260622185500TEST01",
                "WECHAT",
                "WX-HOTEL-TEST-1",
                100L,
                paidAt,
                Map.of()
        ));

        verify(lifecycleMapper, never()).findLinkedChildOrderForUpdate("HTL20260622185500TEST01", "TICKET");
        verify(thirdPartyService, never()).sendZhiyoubaoCode(any());
        verify(thirdPartyService, never()).uploadShendaBill(any());
    }

    @Test
    void zhiyoubaoCallbackShouldSyncExistingTicketInstanceUsage() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 22, 11, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001",
                "ZTB-TK-001",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"ticketCode\":\"ZTB-TK-001\"}}",
                null
        );
        OrderLifecycleMapper.TicketInstanceRow existing = new OrderLifecycleMapper.TicketInstanceRow(
                "ZTB-TK-001",
                "TKT202606220001",
                "乐园门票",
                "unused",
                2,
                2,
                0,
                "none"
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "PROD-1",
                "TICKET",
                "乐园门票",
                "ticket",
                "brand",
                6800L,
                2,
                13600L,
                "{\"visitDate\":\"2026-06-30\"}"
        );

        when(lifecycleMapper.findTicketFulfillmentForCallback(eq("TKT202606220001"), eq("LINE-1"), eq("ZTB-TK-001")))
                .thenReturn(fulfillment);
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findTicketInstanceByTicketNo("ZTB-TK-001")).thenReturn(existing);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));

        service.handleZhiyoubaoOrderStatusCallback(new ZhiyoubaoOrderStatusCallbackRequest(
                "TKT202606220001",
                "LINE-1",
                "ZTB-TK-001",
                "ZTB-TK-001",
                "checking",
                "checking",
                "checking",
                1,
                2,
                0,
                ZhiyoubaoCallbackBusinessType.TICKET_VERIFY,
                Map.of("source", "CALLBACK", "verifyPoint", "Gate-A")
        ));

        verify(lifecycleMapper).updateTicketInstanceState(
                eq("ZTB-TK-001"),
                eq("partiallyUsed"),
                eq(1),
                eq(1),
                eq("none"),
                eq("zhiyoubao"),
                any(),
                any(String.class),
                eq("order-service"),
                any()
        );
        verify(lifecycleMapper).insertTicketInstanceOperationLog(
                any(String.class),
                eq("ZTB-TK-001"),
                eq("TKT202606220001"),
                eq("verify"),
                eq("success"),
                eq("thirdparty"),
                eq("zhiyoubao"),
                eq("zhiyoubao"),
                eq("unused"),
                eq("partiallyUsed"),
                eq("ZHIYOUBAO_CALLBACK"),
                any(String.class),
                any(String.class),
                any(String.class),
                any()
        );
    }

    @Test
    void zhiyoubaoAggregateCallbackShouldDistributeUsageToLocalTicketInstances() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        String orderNo = "TKT202606220001";
        String aggregateOrderCode = orderNo + "-LINE-1";
        String firstTicketNo = aggregateOrderCode + "-1";
        String secondTicketNo = aggregateOrderCode + "-2";
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 22, 11, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.FulfillmentRow firstFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-1",
                orderNo,
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                aggregateOrderCode,
                firstTicketNo,
                "{\"fields\":{\"subOrderCode\":\"" + aggregateOrderCode
                        + "\",\"localTicketCode\":\"" + firstTicketNo
                        + "\",\"aggregateQuantity\":\"2\",\"ticketIndex\":\"1\",\"usedNum\":\"0\",\"totalNum\":\"1\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow secondFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-2",
                orderNo,
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                aggregateOrderCode,
                secondTicketNo,
                "{\"fields\":{\"subOrderCode\":\"" + aggregateOrderCode
                        + "\",\"localTicketCode\":\"" + secondTicketNo
                        + "\",\"aggregateQuantity\":\"2\",\"ticketIndex\":\"2\",\"usedNum\":\"0\",\"totalNum\":\"1\"}}",
                null
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "PROD-1",
                "TICKET",
                "乐园门票",
                "ticket",
                "brand",
                6800L,
                2,
                13600L,
                "{\"visitDate\":\"2026-06-30\"}"
        );
        OrderLifecycleMapper.TicketInstanceRow firstTicket = new OrderLifecycleMapper.TicketInstanceRow(
                firstTicketNo, orderNo, "乐园门票", "unused", 1, 1, 0, "none"
        );
        OrderLifecycleMapper.TicketInstanceRow secondTicket = new OrderLifecycleMapper.TicketInstanceRow(
                secondTicketNo, orderNo, "乐园门票", "unused", 1, 1, 0, "none"
        );

        when(lifecycleMapper.findTicketFulfillmentForCallback(orderNo, aggregateOrderCode, aggregateOrderCode))
                .thenReturn(firstFulfillment);
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(firstFulfillment, secondFulfillment));
        when(lifecycleMapper.findTicketInstanceByTicketNo(firstTicketNo)).thenReturn(firstTicket);
        when(lifecycleMapper.findTicketInstanceByTicketNo(secondTicketNo)).thenReturn(secondTicket);

        service.handleZhiyoubaoOrderStatusCallback(new ZhiyoubaoOrderStatusCallbackRequest(
                orderNo,
                aggregateOrderCode,
                null,
                aggregateOrderCode,
                "checking",
                "checking",
                "checking",
                1,
                2,
                0,
                ZhiyoubaoCallbackBusinessType.TICKET_VERIFY,
                Map.of("source", "CALLBACK", "verifyPoint", "Gate-A")
        ));

        verify(lifecycleMapper).updateFulfillmentFromCallback(
                eq("FF-1"), eq("FULFILLED"), eq(firstTicketNo), any(String.class), eq(null)
        );
        verify(lifecycleMapper).updateFulfillmentFromCallback(
                eq("FF-2"), eq("WAIT_USE"), eq(secondTicketNo), any(String.class), eq(null)
        );
        verify(lifecycleMapper).updateTicketInstanceState(
                eq(firstTicketNo),
                eq("used"),
                eq(0),
                eq(1),
                eq("none"),
                eq("zhiyoubao"),
                any(),
                any(String.class),
                eq("order-service"),
                any()
        );
        verify(lifecycleMapper, never()).updateTicketInstanceState(
                eq(secondTicketNo), any(), anyInt(), anyInt(), any(), any(), any(), any(), any(), any()
        );
        verify(lifecycleMapper).updateStatus(
                orderNo, List.of("WAIT_USE"), "PART_USED", "PART_USED", null, null
        );
    }

    @Test
    void zhiyoubaoVerifyCallbackShouldMarkPackageTicketItemPartialWhenSomeCodesUsed() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(lifecycleMapper);
        String orderNo = "TKT202608311930566879J222X";
        String firstTicketNo = orderNo + "-1-1";
        String secondTicketNo = orderNo + "-1-2";
        String thirdTicketNo = orderNo + "-1-3";
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 8, 31, 19, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow(orderNo, "WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-PKG-1",
                orderNo,
                "1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                orderNo,
                firstTicketNo,
                "{\"fields\":{\"orderCode\":\"" + orderNo + "\",\"ticketCode\":\"" + firstTicketNo + "\"},"
                        + "\"shortLinkCodes\":{\"items\":["
                        + "{\"title\":\"成人票\",\"assistCheckNo\":\"8256642640913\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTE=\"},"
                        + "{\"title\":\"成人票\",\"assistCheckNo\":\"8256454368513\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QTI=\"},"
                        + "{\"title\":\"儿童票\",\"assistCheckNo\":\"8256475500513\",\"checkStatus\":\"un_check\",\"codeImage\":\"/9j/QzE=\"}"
                        + "]}}",
                null
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "HKP-PKG-FAMILY-1088",
                "TICKET",
                "家庭套餐",
                "package",
                "brand",
                108800L,
                1,
                108800L,
                "{\"productType\":\"package\"}"
        );
        OrderLifecycleMapper.TicketInstanceRow usedTicket = new OrderLifecycleMapper.TicketInstanceRow(
                firstTicketNo, orderNo, "指定日二日门票（2大1小）", "used", 1, 0, 1, "none"
        );
        OrderLifecycleMapper.TicketInstanceRow unusedAdult = new OrderLifecycleMapper.TicketInstanceRow(
                secondTicketNo, orderNo, "指定日二日门票（2大1小）", "unused", 1, 1, 0, "none"
        );
        OrderLifecycleMapper.TicketInstanceRow unusedChild = new OrderLifecycleMapper.TicketInstanceRow(
                thirdTicketNo, orderNo, "指定日二日门票（2大1小）", "unused", 1, 1, 0, "none"
        );
        OrderLifecycleMapper.PackageFulfillmentRow ticketItem = new OrderLifecycleMapper.PackageFulfillmentRow(
                orderNo,
                null,
                "PKG_ITEM_TICKET_2",
                "TICKET",
                "指定日二日门票（2大1小）",
                1,
                0,
                "ZHIYOUBAO",
                "ZHIYOUBAO",
                "UNUSED",
                null,
                "{}"
        );
        OrderLifecycleMapper.PackageFulfillmentRow diningItem = new OrderLifecycleMapper.PackageFulfillmentRow(
                orderNo,
                null,
                "PKG_ITEM_DINING_1",
                "DINING",
                "餐饮家庭套餐",
                1,
                0,
                "MEMBER_COUPON",
                "POS",
                "UNUSED",
                "CPN-DINING-1",
                "{}"
        );

        when(lifecycleMapper.findTicketFulfillmentForCallback(eq(orderNo), eq("1"), eq(firstTicketNo)))
                .thenReturn(fulfillment);
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row);
        when(lifecycleMapper.findTicketInstanceByTicketNo(firstTicketNo)).thenReturn(usedTicket);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO")).thenReturn(List.of(fulfillment));
        when(lifecycleMapper.findPackageFulfillments(orderNo)).thenReturn(List.of(ticketItem, diningItem));
        when(lifecycleMapper.findTicketInstancesByOrderNo(orderNo))
                .thenReturn(List.of(usedTicket, unusedAdult, unusedChild));

        service.handleZhiyoubaoOrderStatusCallback(new ZhiyoubaoOrderStatusCallbackRequest(
                orderNo,
                "1",
                firstTicketNo,
                firstTicketNo,
                "checking",
                "checking",
                "checking",
                1,
                1,
                0,
                ZhiyoubaoCallbackBusinessType.TICKET_VERIFY,
                Map.of("source", "CALLBACK", "verifyPoint", "Gate-A", "oAssistCheckNo", "8256642640913")
        ));

        ArgumentCaptor<String> payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(lifecycleMapper).updateFulfillmentFromCallback(
                eq("FF-PKG-1"),
                eq("FULFILLED"),
                eq(firstTicketNo),
                payloadCaptor.capture(),
                eq(null)
        );
        assertThat(payloadCaptor.getValue())
                .contains("\"assistCheckNo\":\"8256642640913\"")
                .contains("\"checkStatus\":\"checked\"")
                .contains("\"assistCheckNo\":\"8256454368513\"");
        assertThat(payloadCaptor.getValue().indexOf("\"checkStatus\":\"checked\""))
                .isLessThan(payloadCaptor.getValue().lastIndexOf("\"checkStatus\":\"un_check\""));
        verify(lifecycleMapper).markPackageFulfillmentUsed(orderNo, "PKG_ITEM_TICKET_2", 0, "PARTIAL");
        verify(lifecycleMapper, never()).markPackageFulfillmentUsed(eq(orderNo), eq("PKG_ITEM_DINING_1"), anyInt(), any());
    }

    @Test
    void zhiyoubaoReturnCallbackShouldAutoApproveApplicationAndRefundWithZhiyoubaoSource() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 15, 17, 20, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-RETURN-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001",
                "ZTB-RETURN-001",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"ticketCode\":\"ZTB-RETURN-001\"}}",
                null
        );
        OrderLifecycleMapper.TicketInstanceRow existing = new OrderLifecycleMapper.TicketInstanceRow(
                "ZTB-RETURN-001",
                "TKT202606220001",
                "乐园门票",
                "unused",
                1,
                1,
                0,
                "none"
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "PROD-1",
                "TICKET",
                "乐园门票",
                "ticket",
                "brand",
                13600L,
                1,
                13600L,
                "{\"visitDate\":\"2026-07-15\"}"
        );
        OrderLifecycleMapper.AftersaleApplicationRow application = new OrderLifecycleMapper.AftersaleApplicationRow(
                "AFTERSALE_20260715172000_HKP001",
                "pendingReview",
                "{\"requestedAmount\":13600,\"aftersaleStatus\":\"pendingReview\",\"refundSource\":\"MINI_PROGRAM\"}",
                updatedAt,
                updatedAt
        );

        when(lifecycleMapper.findTicketFulfillmentForCallback("TKT202606220001", null, "ZTB-RETURN-001"))
                .thenReturn(fulfillment);
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findTicketInstanceByTicketNo("ZTB-RETURN-001")).thenReturn(existing);
        when(lifecycleMapper.findLatestRefundApplication("TKT202606220001")).thenReturn(application);
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(fulfillment));
        when(lifecycleMapper.findTicketInstancesByOrderNo("TKT202606220001")).thenReturn(List.of());
        when(lifecycleMapper.updateAftersaleApplication(
                eq("AFTERSALE_20260715172000_HKP001"),
                eq("completed"),
                any(String.class),
                eq("zhiyoubao-callback"),
                any(OffsetDateTime.class)
        )).thenReturn(1);
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR20260715172000HKP001",
                "refundStatus", "SUCCESS"
        )));
        when(promotionClient.refundReturnCoupons(any()))
                .thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));

        OrderOperationResponse response = service.handleZhiyoubaoOrderStatusCallback(
                new ZhiyoubaoOrderStatusCallbackRequest(
                        "TKT202606220001",
                        null,
                        "ZTB-RETURN-001",
                        "ZTB-RETURN-001",
                        "cancel",
                        "cancel",
                        "cancel",
                        0,
                        1,
                        1,
                        ZhiyoubaoCallbackBusinessType.TICKET_RETURN,
                        Map.of("status", "cancel", "checkNum", "0", "returnNum", "1", "total", "1")
                )
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        assertThat(response.message()).isEqualTo("智游宝退票回调已自动审核并退款");
        assertThat(response.data())
                .containsEntry("aftersaleNo", "AFTERSALE_20260715172000_HKP001")
                .containsEntry("aftersaleStatus", "completed")
                .containsEntry("refundSource", "ZHIYOUBAO")
                .containsEntry("refundSourceDisplay", "智游宝退单");
        verify(lifecycleMapper, times(2)).updateFulfillmentFromCallback(
                eq("FF-RETURN-1"),
                eq("REFUNDED"),
                eq("ZTB-RETURN-001"),
                argThat(payload -> payload.contains("\"refundSource\":\"ZHIYOUBAO\"")
                        && payload.contains("\"refundSourceDisplay\":\"智游宝退单\"")),
                eq(null)
        );
        verify(lifecycleMapper).updateStatus(
                "TKT202606220001",
                List.of("WAIT_USE"),
                "REFUNDED",
                "REFUNDED",
                "REFUNDED",
                null
        );
        verify(lifecycleMapper).insertRefund(
                argThat(refundNo -> refundNo != null && refundNo.startsWith("RF") && !refundNo.startsWith("RFZ")),
                eq("TKT202606220001"),
                eq("PAY202606220001"),
                eq("TICKET"),
                eq(13600L),
                eq("PROCESSING"),
                eq("智游宝退票回调自动退款"),
                eq("[\"LINE-1\"]"),
                argThat(payload -> payload.contains("\"refundSource\":\"ZHIYOUBAO\"")
                        && payload.contains("\"refundSourceDisplay\":\"智游宝退单\""))
        );
        verify(payClient).refund(argThat(request -> {
                Object refundNo = request.get("refundNo");
                return refundNo instanceof String text
                        && text.startsWith("RF")
                        && !text.startsWith("RFZ")
                        && Long.valueOf(13600L).equals(request.get("amountCent"));
        }));
        verify(lifecycleMapper).updateAftersaleApplication(
                eq("AFTERSALE_20260715172000_HKP001"),
                eq("completed"),
                argThat(payload -> payload.contains("\"approvedAmount\":13600")
                        && payload.contains("\"aftersaleStatus\":\"completed\"")
                        && payload.contains("\"refundMethod\":\"zhiyoubao\"")
                        && payload.contains("\"refundSource\":\"ZHIYOUBAO\"")
                        && payload.contains("\"source\":\"zhiyoubao-order-status-callback\"")),
                eq("zhiyoubao-callback"),
                any(OffsetDateTime.class)
        );
        verify(thirdPartyService, never()).queryZhiyoubaoOrder(any(String.class));
        verify(thirdPartyService, never()).returnZhiyoubaoTicket(any());
        verify(lifecycleMapper).updateTicketInstanceState(
                eq("ZTB-RETURN-001"),
                eq("refunded"),
                eq(1),
                eq(0),
                eq("succeeded"),
                eq(""),
                eq(null),
                any(String.class),
                eq("order-service"),
                any(OffsetDateTime.class)
        );
        verify(lifecycleMapper).insertTicketInstanceOperationLog(
                any(String.class),
                eq("ZTB-RETURN-001"),
                eq("TKT202606220001"),
                eq("refund"),
                eq("success"),
                eq("thirdparty"),
                eq("zhiyoubao"),
                eq(""),
                eq("unused"),
                eq("refunded"),
                eq("ZHIYOUBAO_TICKET_RETURN"),
                eq("智游宝退单"),
                any(String.class),
                any(String.class),
                any(OffsetDateTime.class)
        );
        verify(lifecycleMapper).insertStatusEvent(
                eq("TKT202606220001"),
                eq("ZHIYOUBAO_ORDER_STATUS_CALLBACK"),
                eq("WAIT_USE"),
                eq("WAIT_USE"),
                eq("THIRDPARTY"),
                eq("zhiyoubao"),
                argThat(payload -> payload.contains("\"eventName\":\"智游宝退单\"")
                        && payload.contains("\"callbackType\":\"TICKET_RETURN\""))
        );
    }

    @Test
    void zhiyoubaoAuditFailureCallbackShouldRejectApplicationWithoutRefund() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                payClient,
                mock(OrderThirdPartyService.class)
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 10, 3, 15, 51, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF2026092009272128285222V",
                "TKT202606220001",
                "1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001",
                "TKT202606220001-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\"}}",
                null
        );
        OrderLifecycleMapper.AftersaleApplicationRow application = new OrderLifecycleMapper.AftersaleApplicationRow(
                "RF20261003155100001HKP",
                "pendingReview",
                "{\"requestedAmount\":12900,\"aftersaleStatus\":\"pendingReview\",\"refundSource\":\"MINI_PROGRAM\"}",
                updatedAt,
                updatedAt
        );
        when(lifecycleMapper.findTicketFulfillmentForCallback("TKT202606220001", "TKT202606220001-1", "TKT202606220001-1"))
                .thenReturn(fulfillment);
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findLatestRefundApplication("TKT202606220001")).thenReturn(application);
        when(lifecycleMapper.findTicketInstancesByOrderNo("TKT202606220001")).thenReturn(List.of());
        when(lifecycleMapper.updateAftersaleApplication(
                eq("RF20261003155100001HKP"),
                eq("rejected"),
                any(String.class),
                eq("zhiyoubao-callback"),
                any(OffsetDateTime.class)
        )).thenReturn(1);

        OrderOperationResponse response = service.handleZhiyoubaoOrderStatusCallback(
                new ZhiyoubaoOrderStatusCallbackRequest(
                        "TKT202606220001",
                        "TKT202606220001-1",
                        "",
                        "TKT202606220001-1",
                        "AUDIT_FAILURE",
                        "AUDIT_FAILURE",
                        "AUDIT_FAILURE",
                        0,
                        1,
                        1,
                        ZhiyoubaoCallbackBusinessType.TICKET_RETURN,
                        Map.of(
                                "auditStatus", "failure",
                                "status", "AUDIT_FAILURE",
                                "orderStatus", "AUDIT_FAILURE",
                                "ticketStatus", "AUDIT_FAILURE",
                                "returnNum", "1"
                        )
                )
        );

        assertThat(response.status()).isEqualTo("WAIT_USE");
        assertThat(response.message()).isEqualTo("智游宝退票审核驳回，未退款");
        verify(payClient, never()).refund(any());
        verify(lifecycleMapper, never()).updateFulfillmentFromCallback(
                any(), any(), any(), any(), any()
        );
        verify(lifecycleMapper).updateAftersaleApplication(
                eq("RF20261003155100001HKP"),
                eq("rejected"),
                argThat(payload -> payload.contains("智游宝退票审核驳回")),
                eq("zhiyoubao-callback"),
                any(OffsetDateTime.class)
        );
    }

    @Test
    void zhiyoubaoReturnCallbackShouldRefundPackageOrderWithRefundingItems() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(lifecycleMapper, promotionClient, payClient, thirdPartyService);
        PackageOrderFulfillmentService packageOrderFulfillmentService = mock(PackageOrderFulfillmentService.class);
        service.setPackageOrderFulfillmentService(packageOrderFulfillmentService);
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 9, 1, 14, 29, 51, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-PKG-RETURN-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001",
                "ZTB-PKG-RETURN-001",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"subOrderCode\":\"TKT202606220001-1-1\"}}",
                null
        );
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "PROD-1",
                "TICKET",
                "指定日二日门票（2大1小）",
                "ticket",
                "brand",
                108800L,
                1,
                108800L,
                "{\"visitDate\":\"2026-08-31\"}"
        );
        OrderLifecycleMapper.AftersaleApplicationRow application = new OrderLifecycleMapper.AftersaleApplicationRow(
                "RF2026090114295112485222G",
                "pendingReview",
                "{\"requestedAmount\":108800,\"aftersaleStatus\":\"pendingReview\",\"refundSource\":\"MINI_PROGRAM\"}",
                updatedAt,
                updatedAt
        );
        when(lifecycleMapper.findTicketFulfillmentForCallback("TKT202606220001", "TKT202606220001-1-1", null))
                .thenReturn(fulfillment);
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findLatestRefundApplication("TKT202606220001")).thenReturn(application);
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(fulfillment));
        when(lifecycleMapper.findTicketInstancesByOrderNo("TKT202606220001")).thenReturn(List.of());
        when(lifecycleMapper.findTicketInstanceByTicketNo("ZTB-PKG-RETURN-001")).thenReturn(null);
        when(lifecycleMapper.updateAftersaleApplication(
                eq("RF2026090114295112485222G"),
                eq("completed"),
                any(String.class),
                eq("zhiyoubao-callback"),
                any(OffsetDateTime.class)
        )).thenReturn(1);
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR2026090114295100HKP001",
                "refundStatus", "SUCCESS"
        )));
        when(promotionClient.refundReturnCoupons(any()))
                .thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));
        // 套餐子项在小程序申请退款时已全部 REFUNDING；回调退款请求只带订单门票行号。
        when(packageOrderFulfillmentService.packageItemNos("TKT202606220001"))
                .thenReturn(java.util.Set.of("PKG_ITEM_TICKET_2"));
        when(packageOrderFulfillmentService.allRefundablePackageItems("TKT202606220001", true))
                .thenReturn(Map.of("PKG_ITEM_TICKET_2", 1));
        when(packageOrderFulfillmentService.coversAllUnusedItems("TKT202606220001", Set.of("PKG_ITEM_TICKET_2")))
                .thenReturn(true);

        OrderOperationResponse response = service.handleZhiyoubaoOrderStatusCallback(
                new ZhiyoubaoOrderStatusCallbackRequest(
                        "TKT202606220001",
                        "TKT202606220001-1-1",
                        null,
                        null,
                        "RETREAT_SUCCESS",
                        "RETREAT_SUCCESS",
                        "RETREAT_SUCCESS",
                        0,
                        1,
                        1,
                        ZhiyoubaoCallbackBusinessType.TICKET_RETURN,
                        Map.of(
                                "orderCode", "TKT202606220001",
                                "subOrderCode", "TKT202606220001-1-1",
                                "auditStatus", "success",
                                "status", "RETREAT_SUCCESS",
                                "returnNum", "1",
                                "total", "1"
                        )
                )
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        assertThat(response.message()).isEqualTo("智游宝退票回调已自动审核并退款");
        // 回调退款请求带订单行号而非套餐子项号，必须回退为全部可退套餐子项，允许 REFUNDING。
        verify(packageOrderFulfillmentService).allRefundablePackageItems("TKT202606220001", true);
        verify(packageOrderFulfillmentService).assertRefundable("TKT202606220001", Set.of("PKG_ITEM_TICKET_2"), true);
        verify(payClient).refund(argThat(request -> Long.valueOf(13600L).equals(request.get("amountCent"))));
    }

    @Test
    void duplicateZhiyoubaoReturnCallbackShouldNotRefundAgain() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                payClient,
                mock(OrderThirdPartyService.class)
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 15, 17, 25, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("REFUNDED", "REFUNDED", "REFUNDED", updatedAt);
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-RETURN-1",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "REFUNDED",
                "ZHIYOUBAO",
                "TKT202606220001",
                "ZTB-RETURN-001",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"ticketCode\":\"ZTB-RETURN-001\",\"returnNum\":\"1\"}}",
                null
        );
        OrderLifecycleMapper.TicketInstanceRow existing = new OrderLifecycleMapper.TicketInstanceRow(
                "ZTB-RETURN-001",
                "TKT202606220001",
                "乐园门票",
                "refunded",
                1,
                0,
                0,
                "succeeded"
        );

        when(lifecycleMapper.findTicketFulfillmentForCallback("TKT202606220001", null, "ZTB-RETURN-001"))
                .thenReturn(fulfillment);
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of());
        when(lifecycleMapper.findTicketInstanceByTicketNo("ZTB-RETURN-001")).thenReturn(existing);

        OrderOperationResponse response = service.handleZhiyoubaoOrderStatusCallback(
                new ZhiyoubaoOrderStatusCallbackRequest(
                        "TKT202606220001",
                        null,
                        "ZTB-RETURN-001",
                        "ZTB-RETURN-001",
                        "RETREAT_SUCCESS",
                        "RETREAT_SUCCESS",
                        "RETREAT_SUCCESS",
                        0,
                        1,
                        1,
                        ZhiyoubaoCallbackBusinessType.TICKET_RETURN,
                        Map.of("status", "RETREAT_SUCCESS", "returnNum", "1", "totalNum", "1")
                )
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        assertThat(response.message()).isEqualTo("智游宝退票回调已处理");
        verify(payClient, never()).refund(any());
        verify(lifecycleMapper, never()).insertRefund(
                any(), any(), any(), any(), anyLong(), any(), any(), any(), any()
        );
    }

    @Test
    void zhiyoubaoReturnCallbackShouldOnlyRefundTicketWhenMixedWithLocalFastPass() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPromotionClient promotionClient = mock(OrderPromotionClient.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                promotionClient,
                payClient,
                mock(OrderThirdPartyService.class)
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 31, 9, 14, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT202607301017408729J222Q",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "WECHAT",
                "L3",
                37000L,
                0L,
                0L,
                0L,
                37000L,
                "quote-1",
                "",
                "[]",
                "PAY202607301017406185f77546fc",
                "REFUNDED",
                "NONE",
                "张三",
                "13800000000",
                "",
                "{}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
        OrderLifecycleMapper.FulfillmentRow zybFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ZYB-1",
                "TKT202607301017408729J222Q",
                "1",
                "TICKET",
                "TICKET_CODE",
                "REFUNDED",
                "ZHIYOUBAO",
                "TKT202607301017408729J222Q",
                "TKT202607301017408729J222Q-1",
                "{\"source\":\"ZHIYOUBAO\",\"fields\":{\"status\":\"RETREAT_SUCCESS\",\"returnNum\":\"1\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow fastPassFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-FP-1",
                "TKT202607301017408729J222Q",
                "2",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "LOCAL",
                null,
                "TK202607301017474899J222J",
                "{\"source\":\"LOCAL_FAST_PASS\",\"fields\":{\"usedNum\":\"0\",\"totalNum\":\"1\"}}",
                null
        );
        OrderLifecycleMapper.OrderItemRow ticketItem = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "PROD-TICKET",
                "TICKET",
                "当日成人票",
                "ticket",
                "brand",
                29000L,
                1,
                29000L,
                "{\"visitDate\":\"2026-07-30\"}"
        );
        OrderLifecycleMapper.OrderItemRow fastPassItem = new OrderLifecycleMapper.OrderItemRow(
                "2",
                "PROD-FP",
                "TICKET",
                "欢乐漂流天使速享卡",
                "fastPass",
                "brand",
                8000L,
                1,
                8000L,
                "{\"fulfillmentType\":\"LOCAL_FAST_PASS_VOUCHER\",\"productType\":\"fastPass\",\"categorySection\":\"fastPass\"}"
        );
        OrderLifecycleMapper.AftersaleApplicationRow application = new OrderLifecycleMapper.AftersaleApplicationRow(
                "AFTERSALE_20260730101805_8f2d4baa",
                "pendingReview",
                "{\"requestedAmount\":37000,\"aftersaleStatus\":\"pendingReview\",\"refundSource\":\"MINI_PROGRAM\"}",
                updatedAt,
                updatedAt
        );
        OrderLifecycleMapper.TicketInstanceRow fastPassInstance = new OrderLifecycleMapper.TicketInstanceRow(
                "TK202607301017474899J222J",
                "TKT202607301017408729J222Q",
                "欢乐漂流天使速享卡",
                "unused",
                1,
                1,
                0,
                "none"
        );

        when(lifecycleMapper.findTicketFulfillmentForCallback(
                "TKT202607301017408729J222Q", null, "TKT202607301017408729J222Q-1"))
                .thenReturn(zybFulfillment);
        when(lifecycleMapper.findOrderForUpdate("TKT202607301017408729J222Q")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202607301017408729J222Q"))
                .thenReturn(List.of(ticketItem, fastPassItem));
        when(lifecycleMapper.findLatestRefundApplication("TKT202607301017408729J222Q")).thenReturn(application);
        when(lifecycleMapper.findFulfillments("TKT202607301017408729J222Q", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(zybFulfillment));
        when(lifecycleMapper.findFulfillments("TKT202607301017408729J222Q", "TICKET", null))
                .thenReturn(List.of(zybFulfillment, fastPassFulfillment));
        when(lifecycleMapper.findTicketInstancesByOrderNo("TKT202607301017408729J222Q"))
                .thenReturn(List.of(fastPassInstance));
        when(lifecycleMapper.sumSuccessfulRefundAmountCent("TKT202607301017408729J222Q")).thenReturn(0L);
        when(lifecycleMapper.updateAftersaleApplication(
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                any(OffsetDateTime.class)
        )).thenReturn(1);
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of(
                "payRefundNo", "PFR20260731091400HKP001",
                "refundStatus", "SUCCESS"
        )));
        when(promotionClient.refundReturnCoupons(any()))
                .thenReturn(ApiResponse.ok(Map.of("returnedCount", 0)));

        OrderOperationResponse response = service.handleZhiyoubaoOrderStatusCallback(
                new ZhiyoubaoOrderStatusCallbackRequest(
                        "TKT202607301017408729J222Q",
                        null,
                        "TKT202607301017408729J222Q-1",
                        "TKT202607301017408729J222Q-1",
                        "RETREAT_SUCCESS",
                        "RETREAT_SUCCESS",
                        "RETREAT_SUCCESS",
                        0,
                        2,
                        1,
                        ZhiyoubaoCallbackBusinessType.TICKET_RETURN,
                        Map.of("status", "RETREAT_SUCCESS", "returnNum", "1", "totalNum", "2")
                )
        );

        assertThat(response.status()).isEqualTo("PART_REFUNDED");
        assertThat(response.message()).contains("部分退款");
        assertThat(response.data()).containsEntry("aftersaleStatus", "pendingReview");
        verify(payClient).refund(argThat(request ->
                Long.valueOf(29000L).equals(request.get("amountCent"))
        ));
        verify(lifecycleMapper, never()).updateFulfillmentFromCallback(
                eq("FF-FP-1"),
                eq("REFUNDED"),
                any(),
                any(String.class),
                eq(null)
        );
        verify(lifecycleMapper, never()).updateTicketInstanceRefunded(
                eq("TK202607301017474899J222J"),
                eq("order-service"),
                any(OffsetDateTime.class)
        );
        verify(lifecycleMapper).updateAftersaleApplication(
                eq("AFTERSALE_20260730101805_8f2d4baa"),
                eq("pendingReview"),
                argThat(payload -> payload.contains("\"ticketRefundAmountCent\":29000")
                        && payload.contains("本地快速通待另行退款")),
                eq("zhiyoubao-callback"),
                any(OffsetDateTime.class)
        );
        verify(lifecycleMapper).updateStatus(
                eq("TKT202607301017408729J222Q"),
                any(),
                eq("PART_REFUNDED"),
                eq(null),
                eq("PART_REFUNDED"),
                eq(null)
        );
    }

    @Test
    void aggregateZhiyoubaoDuplicateQrCallbackWithSameUsedNumShouldNotIgnoreAsRegression() {
        // 未携带 checkNum/checkBatchNo 的兼容回调仍按累计进度处理，不能把重复 usedNum=1 累加。
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderPayClient.class),
                mock(OrderThirdPartyService.class)
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 8, 5, 12, 13, 0, 0, ZoneOffset.ofHours(8));
        String orderNo = "TKT202608051212216569J222W";
        String aggregateOrderCode = orderNo + "-1";
        OrderLifecycleMapper.OrderRow row = ticketOrderRow(orderNo, "PART_USED", "PART_USED", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-TICKET-ADULT-001",
                "TICKET",
                "当日成人票（1日升级2日）",
                "ticket",
                "HKP",
                29000L,
                2,
                58000L,
                "{\"visitDate\":\"2026-08-05\",\"zhiyoubaoGoodsCode\":\"PST202607091174328\"}"
        );
        OrderLifecycleMapper.FulfillmentRow usedTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-1",
                orderNo,
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "FULFILLED",
                "ZHIYOUBAO",
                aggregateOrderCode,
                aggregateOrderCode + "-1",
                "{\"usedNum\":1,\"totalNum\":1,\"groupUsedNum\":1,\"groupTotalNum\":2,"
                        + "\"fields\":{\"subOrderCode\":\"" + aggregateOrderCode
                        + "\",\"aggregateQuantity\":\"2\",\"ticketIndex\":\"1\",\"usedNum\":\"1\",\"totalNum\":\"1\","
                        + "\"groupUsedNum\":\"1\",\"localTicketCode\":\"" + aggregateOrderCode + "-1\"},"
                        + "\"callback\":{\"usedNum\":1,\"totalNum\":2,\"fields\":{\"usedNum\":\"1\",\"totalNum\":\"2\"}}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow unusedTicket = new OrderLifecycleMapper.FulfillmentRow(
                "FF-2",
                orderNo,
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                aggregateOrderCode,
                aggregateOrderCode + "-2",
                "{\"usedNum\":0,\"totalNum\":1,\"groupUsedNum\":1,\"groupTotalNum\":2,"
                        + "\"fields\":{\"subOrderCode\":\"" + aggregateOrderCode
                        + "\",\"aggregateQuantity\":\"2\",\"ticketIndex\":\"2\",\"usedNum\":\"0\",\"totalNum\":\"1\","
                        + "\"groupUsedNum\":\"1\",\"localTicketCode\":\"" + aggregateOrderCode + "-2\"},"
                        + "\"callback\":{\"usedNum\":1,\"totalNum\":2,\"fields\":{\"usedNum\":\"1\",\"totalNum\":\"2\"}}}",
                null
        );

        when(lifecycleMapper.findTicketFulfillmentForCallback(orderNo, aggregateOrderCode, aggregateOrderCode + "-2"))
                .thenReturn(unusedTicket);
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(usedTicket, unusedTicket));
        when(lifecycleMapper.findTicketInstanceByTicketNo(any())).thenReturn(null);

        OrderOperationResponse response = service.handleZhiyoubaoOrderStatusCallback(
                new ZhiyoubaoOrderStatusCallbackRequest(
                        orderNo,
                        aggregateOrderCode,
                        aggregateOrderCode + "-2",
                        aggregateOrderCode + "-2",
                        "PART_USED",
                        "PART_USED",
                        "check",
                        1,
                        2,
                        0,
                        ZhiyoubaoCallbackBusinessType.TICKET_VERIFY,
                        Map.of("status", "check", "usedNum", "1", "totalNum", "2")
                )
        );

        assertThat(response.operation()).isEqualTo("ZHIYOUBAO_ORDER_STATUS_CALLBACK");
        assertThat(response.status()).isEqualTo("PART_USED");
        assertThat(response.message()).isEqualTo("智游宝订单状态已同步");
        verify(lifecycleMapper, never()).insertStatusEvent(
                eq(orderNo),
                eq("ZHIYOUBAO_ORDER_STATUS_CALLBACK_IGNORED"),
                any(),
                any(),
                any(),
                any(),
                any()
        );
        verify(lifecycleMapper, times(2)).updateFulfillmentFromCallback(
                any(String.class),
                any(String.class),
                any(String.class),
                any(String.class),
                eq(null)
        );
    }

    @Test
    void aggregateZhiyoubaoDistinctCheckBatchCallbacksShouldAccumulateUsage() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderPayClient.class),
                mock(OrderThirdPartyService.class)
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 8, 11, 10, 51, 0, 0, ZoneOffset.ofHours(8));
        String orderNo = "TKT2026081110474718185222H";
        String aggregateOrderCode = orderNo + "-1";
        OrderLifecycleMapper.OrderRow row = ticketOrderRow(orderNo, "PART_USED", "PART_USED", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-TICKET-ADULT-001",
                "TICKET",
                "当日成人票（1日升级2日）",
                "ticket",
                "HKP",
                29000L,
                2,
                58000L,
                "{\"visitDate\":\"2026-08-11\",\"zhiyoubaoGoodsCode\":\"PST202607091174328\"}"
        );
        OrderLifecycleMapper.FulfillmentRow usedTicket = aggregateCallbackFulfillment(
                "FF-1", orderNo, aggregateOrderCode, 1, "FULFILLED", 1, "BATCH-1", "BATCH-1");
        OrderLifecycleMapper.FulfillmentRow unusedTicket = aggregateCallbackFulfillment(
                "FF-2", orderNo, aggregateOrderCode, 2, "WAIT_USE", 0, "BATCH-1", "BATCH-1");

        when(lifecycleMapper.findTicketFulfillmentForCallback(orderNo, aggregateOrderCode, null))
                .thenReturn(unusedTicket);
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(usedTicket, unusedTicket));
        when(lifecycleMapper.findTicketInstanceByTicketNo(any())).thenReturn(null);

        OrderOperationResponse response = service.handleZhiyoubaoOrderStatusCallback(
                new ZhiyoubaoOrderStatusCallbackRequest(
                        orderNo,
                        aggregateOrderCode,
                        null,
                        null,
                        "check",
                        "check",
                        "check",
                        1,
                        2,
                        0,
                        ZhiyoubaoCallbackBusinessType.TICKET_VERIFY,
                        Map.of(
                                "status", "check",
                                "checkNum", "1",
                                "total", "2",
                                "checkBatchNo", "BATCH-2",
                                "source", "CALLBACK"
                        )
                )
        );

        assertThat(response.status()).isEqualTo("USED");
        assertThat(response.data()).containsEntry("usedNum", 2);
        verify(lifecycleMapper).updateFulfillmentFromCallback(
                eq("FF-1"), eq("FULFILLED"), any(), any(), eq(null)
        );
        verify(lifecycleMapper).updateFulfillmentFromCallback(
                eq("FF-2"),
                eq("FULFILLED"),
                any(),
                argThat(payload -> payload.contains("\"processedCheckBatchNos\":\"BATCH-1,BATCH-2\"")
                        && payload.contains("\"usedNum\":2")
                        && payload.contains("\"checkNum\":1")),
                eq(null)
        );
        verify(lifecycleMapper).updateStatus(
                orderNo, List.of("PART_USED"), "USED", "FULFILLED", null, null
        );
    }

    @Test
    void aggregateZhiyoubaoDuplicateCheckBatchCallbackShouldRemainIdempotent() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderPayClient.class),
                mock(OrderThirdPartyService.class)
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 8, 11, 10, 51, 0, 0, ZoneOffset.ofHours(8));
        String orderNo = "TKT20260811080537244852229";
        String aggregateOrderCode = orderNo + "-1";
        OrderLifecycleMapper.OrderRow row = ticketOrderRow(orderNo, "PART_USED", "PART_USED", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-TICKET-ADULT-001",
                "TICKET",
                "当日成人票（1日升级2日）",
                "ticket",
                "HKP",
                29000L,
                2,
                58000L,
                "{\"visitDate\":\"2026-08-11\",\"zhiyoubaoGoodsCode\":\"PST202607091174328\"}"
        );
        OrderLifecycleMapper.FulfillmentRow usedTicket = aggregateCallbackFulfillment(
                "FF-1", orderNo, aggregateOrderCode, 1, "FULFILLED", 1, "BATCH-1", "BATCH-1");
        OrderLifecycleMapper.FulfillmentRow unusedTicket = aggregateCallbackFulfillment(
                "FF-2", orderNo, aggregateOrderCode, 2, "WAIT_USE", 0, "BATCH-1", "BATCH-1");

        when(lifecycleMapper.findTicketFulfillmentForCallback(orderNo, aggregateOrderCode, null))
                .thenReturn(unusedTicket);
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(usedTicket, unusedTicket));
        when(lifecycleMapper.findTicketInstanceByTicketNo(any())).thenReturn(null);

        OrderOperationResponse response = service.handleZhiyoubaoOrderStatusCallback(
                new ZhiyoubaoOrderStatusCallbackRequest(
                        orderNo,
                        aggregateOrderCode,
                        null,
                        null,
                        "check",
                        "check",
                        "check",
                        1,
                        2,
                        0,
                        ZhiyoubaoCallbackBusinessType.TICKET_VERIFY,
                        Map.of(
                                "status", "check",
                                "checkNum", "1",
                                "total", "2",
                                "checkBatchNo", "BATCH-1",
                                "source", "CALLBACK"
                        )
                )
        );

        assertThat(response.status()).isEqualTo("PART_USED");
        assertThat(response.data()).containsEntry("usedNum", 1);
        verify(lifecycleMapper).updateFulfillmentFromCallback(
                eq("FF-2"),
                eq("WAIT_USE"),
                any(),
                argThat(payload -> payload.contains("\"processedCheckBatchNos\":\"BATCH-1\"")
                        && !payload.contains("BATCH-1,BATCH-1")),
                eq(null)
        );
        verify(lifecycleMapper).updateStatus(
                orderNo, List.of("PART_USED"), "PART_USED", "PART_USED", null, null
        );
        verify(lifecycleMapper, never()).insertStatusEvent(
                any(), any(), any(), any(), any(), any(), any()
        );
    }

    @Test
    void aggregateZhiyoubaoActiveQueryCanAdvanceAfterDuplicateQrCallbacks() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderPayClient.class),
                mock(OrderThirdPartyService.class)
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 8, 5, 12, 28, 0, 0, ZoneOffset.ofHours(8));
        String orderNo = "TKT202608051224111189J222J";
        String aggregateOrderCode = orderNo + "-1";
        OrderLifecycleMapper.OrderRow row = ticketOrderRow(orderNo, "PART_USED", "PART_USED", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "LINE-1",
                "HKP-TICKET-ADULT-001",
                "TICKET",
                "当日成人票（1日升级2日）",
                "ticket",
                "HKP",
                29000L,
                3,
                87000L,
                "{\"visitDate\":\"2026-08-05\",\"zhiyoubaoGoodsCode\":\"PST202607091174328\"}"
        );
        OrderLifecycleMapper.FulfillmentRow first = aggregateUnitFulfillment(
                "FF-1", orderNo, aggregateOrderCode, 1, "FULFILLED", 1, 1, 3);
        OrderLifecycleMapper.FulfillmentRow second = aggregateUnitFulfillment(
                "FF-2", orderNo, aggregateOrderCode, 2, "WAIT_USE", 0, 1, 3);
        OrderLifecycleMapper.FulfillmentRow third = aggregateUnitFulfillment(
                "FF-3", orderNo, aggregateOrderCode, 3, "WAIT_USE", 0, 1, 3);

        when(lifecycleMapper.findTicketFulfillmentForCallback(orderNo, aggregateOrderCode, null))
                .thenReturn(first);
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(first, second, third));
        when(lifecycleMapper.findTicketInstanceByTicketNo(any())).thenReturn(null);

        OrderOperationResponse response = service.handleZhiyoubaoOrderStatusCallback(
                new ZhiyoubaoOrderStatusCallbackRequest(
                        orderNo,
                        aggregateOrderCode,
                        null,
                        null,
                        "success",
                        "success",
                        "success",
                        3,
                        3,
                        0,
                        ZhiyoubaoCallbackBusinessType.TICKET_VERIFY,
                        Map.of(
                                "source", "ACTIVE_QUERY",
                                "status", "success",
                                "usedNum", "3",
                                "totalNum", "3",
                                "alreadyCheckNum", "3"
                        )
                )
        );

        assertThat(response.operation()).isEqualTo("ZHIYOUBAO_ORDER_STATUS_CALLBACK");
        assertThat(response.status()).isEqualTo("USED");
        assertThat(response.message()).isEqualTo("智游宝订单状态已同步");
        verify(lifecycleMapper).updateStatus(
                orderNo,
                List.of("PART_USED"),
                "USED",
                "FULFILLED",
                null,
                null
        );
        verify(lifecycleMapper, never()).insertStatusEvent(
                eq(orderNo),
                eq("ZHIYOUBAO_ORDER_STATUS_CALLBACK_IGNORED"),
                any(),
                any(),
                any(),
                any(),
                any()
        );
        // 主动查询不写成功时间线
        verify(lifecycleMapper, never()).insertStatusEvent(
                eq(orderNo),
                eq("ZHIYOUBAO_ORDER_STATUS_CALLBACK"),
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void zhiyoubaoActiveQueryReturnShouldNotAutoRefund() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderPayClient payClient = mock(OrderPayClient.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                payClient,
                thirdPartyService
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 21, 10, 0, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-ACTIVE-RETURN-1",
                "TKT202607210954404129J222H",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202607210954404129J222H-1",
                "TKT202607210954404129J222H-1",
                "{\"fields\":{\"orderCode\":\"TKT202607210954404129J222H\",\"usedNum\":\"0\",\"aggregateQuantity\":\"3\"}}",
                null
        );
        OrderLifecycleMapper.AftersaleApplicationRow application = new OrderLifecycleMapper.AftersaleApplicationRow(
                "AFTERSALE_20260721100008_2a3cfcd4",
                "pendingReview",
                "{\"requestedAmount\":39900,\"aftersaleStatus\":\"pendingReview\",\"refundSource\":\"MINI_PROGRAM\"}",
                updatedAt,
                updatedAt
        );
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202607210954404129J222H"))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "QUERY_ORDER_RES",
                        "0",
                        "成功",
                        "",
                        Map.of(
                                "quantity", "3",
                                "alreadyCheckNum", "0",
                                "returnNum", "3",
                                "orderCode", "20260721103707002711",
                                "scenicThirdCode", "TKT202607210954404129J222H-1"
                        )
                ));
        when(lifecycleMapper.findTicketFulfillmentForCallback(
                "TKT202607210954404129J222H",
                "TKT202607210954404129J222H-1",
                "TKT202607210954404129J222H-1"
        )).thenReturn(fulfillment);
        when(lifecycleMapper.findOrderForUpdate("TKT202607210954404129J222H")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202607210954404129J222H")).thenReturn(List.of());
        when(lifecycleMapper.findLatestRefundApplication("TKT202607210954404129J222H")).thenReturn(application);
        when(lifecycleMapper.findFulfillments("TKT202607210954404129J222H", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(fulfillment));

        ZhiyoubaoGatewayResponse response = service.syncZhiyoubaoCheckStatus("TKT202607210954404129J222H");

        assertThat(response.success()).isTrue();
        verify(payClient, never()).refund(any());
        verify(lifecycleMapper, never()).insertRefund(
                any(), any(), any(), any(), anyLong(), any(), any(), any(), any()
        );
        verify(lifecycleMapper, never()).updateAftersaleApplication(
                any(), eq("completed"), any(), any(), any()
        );
        verify(lifecycleMapper, never()).updateStatus(
                eq("TKT202607210954404129J222H"),
                any(),
                eq("REFUNDED"),
                any(),
                any(),
                any()
        );
    }

    @Test
    void zhiyoubaoActiveSyncShouldUseOrderDetailAndMarkFullyCheckedOrderUsed() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                thirdPartyService
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 11, 16, 30, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.FulfillmentRow fulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF20260711161325642852222",
                "TKT202606220001",
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                "TKT202606220001-1",
                "TKT202606220001-1",
                "{\"fields\":{\"orderCode\":\"TKT202606220001\",\"usedNum\":\"0\"}}",
                null
        );
        when(thirdPartyService.queryZhiyoubaoOrder("TKT202606220001"))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "QUERY_ORDER_RES",
                        "0",
                        "成功",
                        "",
                        Map.of(
                                "quantity", "1",
                                "alreadyCheckNum", "1",
                                "returnNum", "0",
                                "orderCode", "20260711100002617952",
                                "scenicThirdCode", "TKT202606220001-1",
                                "linkMobile", "13800000000"
                        )
                ));
        when(lifecycleMapper.findTicketFulfillmentForCallback(
                "TKT202606220001",
                "TKT202606220001-1",
                "TKT202606220001-1"
        )).thenReturn(fulfillment);
        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of());

        ZhiyoubaoGatewayResponse response = service.syncZhiyoubaoCheckStatus("TKT202606220001");

        assertThat(response.success()).isTrue();
        verify(thirdPartyService).queryZhiyoubaoOrder("TKT202606220001");
        verify(thirdPartyService, never()).queryZhiyoubaoCheckStatus(any(String.class));
        verify(lifecycleMapper).updateFulfillmentFromCallback(
                eq("FF20260711161325642852222"),
                eq("FULFILLED"),
                eq("TKT202606220001-1"),
                argThat(payload -> payload.contains("\"alreadyCheckNum\":\"1\"")
                        && !payload.contains("13800000000")),
                eq(null)
        );
        verify(lifecycleMapper).updateStatus(
                eq("TKT202606220001"),
                eq(List.of("WAIT_USE")),
                eq("USED"),
                eq("FULFILLED"),
                eq(null),
                eq(null)
        );
        verify(lifecycleMapper, never()).insertStatusEvent(
                eq("TKT202606220001"),
                eq("ZHIYOUBAO_ORDER_STATUS_CALLBACK"),
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }

    @Test
    void zhiyoubaoActiveSyncShouldPreserveEveryScenicOrderAndMarkMainOrderPartUsed() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        UnifiedOrderService service = service(
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                thirdPartyService
        );
        String orderNo = "TKT2026071316083541885222N";
        String firstTicketNo = orderNo + "-1-1";
        String secondTicketNo = orderNo + "-1-2";
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 7, 13, 16, 11, 57, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow(
                orderNo,
                "WAIT_USE",
                "WAIT_USE",
                "NONE",
                updatedAt
        );
        OrderLifecycleMapper.FulfillmentRow firstFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-HKP-001",
                orderNo,
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                firstTicketNo,
                firstTicketNo,
                "{\"fields\":{\"usedNum\":\"0\",\"totalNum\":\"1\"}}",
                null
        );
        OrderLifecycleMapper.FulfillmentRow secondFulfillment = new OrderLifecycleMapper.FulfillmentRow(
                "FF-HKP-002",
                orderNo,
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                secondTicketNo,
                secondTicketNo,
                "{\"fields\":{\"usedNum\":\"0\",\"totalNum\":\"1\"}}",
                null
        );
        OrderLifecycleMapper.TicketInstanceRow firstTicket = new OrderLifecycleMapper.TicketInstanceRow(
                firstTicketNo, orderNo, "夜公园票", "unused", 1, 1, 0, "none"
        );
        OrderLifecycleMapper.TicketInstanceRow secondTicket = new OrderLifecycleMapper.TicketInstanceRow(
                secondTicketNo, orderNo, "夜公园票", "unused", 1, 1, 0, "none"
        );
        when(thirdPartyService.queryZhiyoubaoOrder(orderNo)).thenReturn(new ZhiyoubaoGatewayResponse(
                "QUERY_ORDER_RES",
                "0",
                "成功",
                "",
                Map.of(
                        "quantity", "2",
                        "orderCode", "HKP-ZYB-MAIN-001",
                        "scenicThirdCode", secondTicketNo,
                        "alreadyCheckNum", "1"
                ),
                List.of(),
                List.of(
                        Map.of(
                                "quantity", "1",
                                "scenicThirdCode", firstTicketNo,
                                "alreadyCheckNum", "0",
                                "returnNum", "0"
                        ),
                        Map.of(
                                "quantity", "1",
                                "scenicThirdCode", secondTicketNo,
                                "alreadyCheckNum", "1",
                                "returnNum", "0"
                        )
                )
        ));
        when(lifecycleMapper.findTicketFulfillmentForCallback(orderNo, firstTicketNo, firstTicketNo))
                .thenReturn(firstFulfillment);
        when(lifecycleMapper.findTicketFulfillmentForCallback(orderNo, secondTicketNo, secondTicketNo))
                .thenReturn(secondFulfillment);
        when(lifecycleMapper.findOrderForUpdate(orderNo)).thenReturn(row, row);
        when(lifecycleMapper.findOrderItems(orderNo)).thenReturn(List.of());
        when(lifecycleMapper.findTicketInstanceByTicketNo(firstTicketNo)).thenReturn(firstTicket);
        when(lifecycleMapper.findTicketInstanceByTicketNo(secondTicketNo)).thenReturn(secondTicket);
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(firstFulfillment, secondFulfillment));

        ZhiyoubaoGatewayResponse response = service.syncZhiyoubaoCheckStatus(orderNo);

        assertThat(response.scenicOrdersOrEmpty()).hasSize(2);
        verify(lifecycleMapper).updateFulfillmentFromCallback(
                eq("FF-HKP-001"), eq("WAIT_USE"), eq(firstTicketNo), any(String.class), eq(null)
        );
        verify(lifecycleMapper).updateFulfillmentFromCallback(
                eq("FF-HKP-002"), eq("FULFILLED"), eq(secondTicketNo), any(String.class), eq(null)
        );
        verify(lifecycleMapper).updateStatus(
                orderNo, List.of("WAIT_USE"), "WAIT_USE", "WAIT_USE", null, null
        );
        verify(lifecycleMapper).updateStatus(
                orderNo, List.of("WAIT_USE"), "PART_USED", "PART_USED", null, null
        );
        verify(lifecycleMapper, never()).updateStatus(
                eq(orderNo), any(), eq("USED"), any(), any(), any()
        );
        verify(lifecycleMapper).updateTicketInstanceState(
                eq(secondTicketNo),
                eq("used"),
                eq(0),
                eq(1),
                eq("none"),
                eq("zhiyoubao"),
                any(),
                any(String.class),
                eq("order-service"),
                any()
        );
    }

    @Test
    void recordOfflinePosSaleShouldFallbackZeroLineAmountToUnitPrice() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        when(lifecycleMapper.findOrderByOrderNo("WXS_DN0052_20260617171559_20")).thenReturn(null);
        when(lifecycleMapper.updatePaid(eq("WXS_DN0052_20260617171559_20"), any(), eq("POS"), any()))
                .thenReturn(1);
        when(catalogMapper.findPosCatalogItemName("10816033345"))
                .thenReturn("MO精灵森林丛林探险纪念3D明信片");
        UnifiedOrderService service = service(catalogMapper, lifecycleMapper);

        service.recordOfflinePosSale(new PosSaleConfirmedMessage(
                "WXS_DN0052_20260617171559_20",
                "LEGACY_10224",
                "openid-gift",
                "L1",
                "MALL",
                "001019",
                "retail",
                1000L,
                1000L,
                0L,
                0L,
                0L,
                0L,
                "POS",
                "CASH",
                "QUOTE-GIFT",
                "PROMO-GIFT",
                List.of("6260718748183547"),
                List.of(new PosSaleConfirmedMessage.Item(
                        "1",
                        "10816033345",
                        "SKU",
                        "10816033345",
                        1000L,
                        1,
                        0L,
                        "1"
                )),
                OffsetDateTime.now().toString(),
                "trace-gift"
        ));

        verify(lifecycleMapper).insertOrderItem(
                eq("WXS_DN0052_20260617171559_20"),
                eq("1"),
                eq("10816033345"),
                eq("SKU"),
                eq("MO精灵森林丛林探险纪念3D明信片"),
                isNull(),
                isNull(),
                eq(1000L),
                eq(1),
                eq(1000L),
                any()
        );
    }

    @Test
    void recordOfflinePosSaleShouldMarkPackageDiningCouponUsedEvenWhenPosOrderExists() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        when(lifecycleMapper.findOrderByOrderNo("CYPOS-2026090103417651"))
                .thenReturn(mock(OrderLifecycleMapper.OrderRow.class));
        when(lifecycleMapper.findPackageFulfillmentsByCouponNos(List.of("6260831270263635"))).thenReturn(List.of(
                new OrderLifecycleMapper.PackageFulfillmentRow(
                        "TKT202608311930566879J222X",
                        "TKT202608311930566879J222X#PKG_ITEM_DINING_1",
                        "PKG_ITEM_DINING_1",
                        "DINING",
                        "餐饮家庭套餐（城堡餐厅）",
                        1,
                        0,
                        "MEMBER_COUPON",
                        "POS",
                        "UNUSED",
                        "6260831270263635",
                        "{\"couponNo\":\"6260831270263635\"}"
                )
        ));
        UnifiedOrderService service = service(lifecycleMapper);

        service.recordOfflinePosSale(new PosSaleConfirmedMessage(
                "CYPOS-2026090103417651",
                "LEGACY_LP00383093",
                "openid-dining",
                "L3",
                "DINING",
                "001",
                "dinRoom",
                39000L,
                39000L,
                0L,
                0L,
                0L,
                0L,
                "POS",
                "CASH",
                "QUOTE-DINING",
                "PROMO-DINING",
                List.of("6260831270263635"),
                List.of(new PosSaleConfirmedMessage.Item(
                        "1",
                        "20100073929",
                        "DISH",
                        "餐饮家庭套餐（1088含）",
                        39000L,
                        1,
                        39000L,
                        "1"
                )),
                OffsetDateTime.now().toString(),
                "trace-dining-coupon"
        ));

        verify(lifecycleMapper).markPackageFulfillmentUsed(
                "TKT202608311930566879J222X",
                "PKG_ITEM_DINING_1",
                1,
                "USED"
        );
        verify(lifecycleMapper, never()).updatePaid(any(), any(), any(), any());
    }

    @Test
    void recordOfflinePosReturnShouldRollbackPackageCouponItemWhenCouponReturned() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderLifecycleMapper.OrderRow posOrder = mock(OrderLifecycleMapper.OrderRow.class);
        when(lifecycleMapper.findOrderByOrderNo("WXS_DN0021_20260901085958_18")).thenReturn(posOrder);
        when(lifecycleMapper.findRefundByNo(startsWith("POSRET"))).thenReturn(null);
        when(lifecycleMapper.updateStatus(
                eq("WXS_DN0021_20260901085958_18"),
                any(),
                eq("REFUNDED"),
                eq(null),
                eq("REFUNDED"),
                eq(null)
        )).thenReturn(1);
        when(lifecycleMapper.findPackageFulfillmentsByCouponNos(List.of("6260831270263866"))).thenReturn(List.of(
                new OrderLifecycleMapper.PackageFulfillmentRow(
                        "TKT202608311930566879J222X",
                        "TKT202608311930566879J222X#PKG_ITEM_MALL_COUPON_7",
                        "PKG_ITEM_MALL_COUPON_7",
                        "MALL_COUPON",
                        "60元商品抵扣券（满300可用）",
                        1,
                        1,
                        "MEMBER_COUPON",
                        "POS",
                        "USED",
                        "6260831270263866",
                        "{\"couponNo\":\"6260831270263866\"}"
                )
        ));
        UnifiedOrderService service = service(lifecycleMapper);

        service.recordOfflinePosReturn(new PosReturnConfirmedMessage(
                "RETDIN20260901154009HKP001",
                "WXS_DN0021_20260901085958_18",
                32900L,
                32900L,
                "Y",
                null,
                0L,
                0L,
                List.of(new PosReturnConfirmedMessage.RefundItem("1", "10603073423", 1, 32900L)),
                OffsetDateTime.now().toString(),
                "trace-coupon-return",
                List.of("6260831270263866")
        ));

        // 券已退回卡包（promotion 返券成功），套餐券子项必须从 USED 回到 UNUSED。
        verify(lifecycleMapper).markPackageFulfillmentUsed(
                "TKT202608311930566879J222X",
                "PKG_ITEM_MALL_COUPON_7",
                0,
                "UNUSED"
        );
    }

    @Test
    void recordOfflinePosSaleShouldHydrateMissingCatalogNameFromShenda() {
        OrderCatalogMapper catalogMapper = mock(OrderCatalogMapper.class);
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyService thirdPartyService = mock(OrderThirdPartyService.class);
        when(lifecycleMapper.findOrderByOrderNo("WXS_DN0020_20260721090224_23")).thenReturn(null);
        when(lifecycleMapper.updatePaid(eq("WXS_DN0020_20260721090224_23"), any(), eq("POS"), any()))
                .thenReturn(1);
        when(catalogMapper.findPosCatalogItemName("10816073281")).thenReturn(null);
        when(thirdPartyService.callShendaMethod(any())).thenReturn(new ShendaMobileApiResponse(Map.of(
                "SUCCESS", "True",
                "DATA", Map.of(
                        "v_sRet", "True",
                        "DATA", List.of(Map.of(
                                "GOODSCODE", "10816073281",
                                "GOODSNAME", "YZ880727三丽鸥家族系列-大耳狗款-单肩补习袋",
                                "GOODSTYPE", "10816",
                                "SELLPRICE", "79",
                                "FID", "63380373"
                        ))
                )
        )));
        UnifiedOrderService service = new UnifiedOrderService(
                catalogMapper,
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderPayClient.class),
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK"
        );

        service.recordOfflinePosSale(new PosSaleConfirmedMessage(
                "WXS_DN0020_20260721090224_23",
                "LEGACY_12607",
                "openid-pos",
                "L1",
                "MALL",
                "001020",
                "retail",
                7900L,
                0L,
                7900L,
                0L,
                0L,
                7900L,
                "POS",
                "CASH",
                "QUOTE-POS",
                "PROMO-POS",
                List.of(),
                List.of(new PosSaleConfirmedMessage.Item(
                        "1",
                        "10816073281",
                        "SKU",
                        "10816073281",
                        7900L,
                        1,
                        7900L,
                        "1"
                )),
                OffsetDateTime.now().toString(),
                "trace-pos-name"
        ));

        verify(catalogMapper).upsertPosShendaGoodsMaster(
                eq("10816073281"),
                eq("YZ880727三丽鸥家族系列-大耳狗款-单肩补习袋"),
                eq("10816"),
                eq("63380373"),
                eq(""),
                eq(7900L),
                eq(""),
                eq("MALL"),
                eq("getJxcGoodsInfoByGoodsCode"),
                any()
        );
        verify(lifecycleMapper).insertOrderItem(
                eq("WXS_DN0020_20260721090224_23"),
                eq("1"),
                eq("10816073281"),
                eq("SKU"),
                eq("YZ880727三丽鸥家族系列-大耳狗款-单肩补习袋"),
                isNull(),
                isNull(),
                eq(7900L),
                eq(1),
                eq(7900L),
                any()
        );
    }

    private UnifiedOrderService service(OrderLifecycleMapper lifecycleMapper) {
        return service(lifecycleMapper, mock(OrderPromotionClient.class), mock(OrderThirdPartyService.class));
    }

    private UnifiedOrderService service(OrderCatalogMapper catalogMapper, OrderLifecycleMapper lifecycleMapper) {
        return new UnifiedOrderService(
                catalogMapper,
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderPayClient.class),
                mock(OrderThirdPartyService.class),
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK",
                DEFAULT_TEST_CLOCK
        );
    }

    private UnifiedOrderService service(
            OrderCatalogMapper catalogMapper,
            OrderLifecycleMapper lifecycleMapper,
            OrderPromotionClient promotionClient,
            OrderPayClient payClient,
            OrderThirdPartyService thirdPartyService
    ) {
        return new UnifiedOrderService(
                catalogMapper,
                lifecycleMapper,
                promotionClient,
                payClient,
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK",
                DEFAULT_TEST_CLOCK
        );
    }

    private UnifiedOrderService service(
            OrderCatalogMapper catalogMapper,
            OrderLifecycleMapper lifecycleMapper,
            OrderPromotionClient promotionClient,
            Clock clock
    ) {
        return new UnifiedOrderService(
                catalogMapper,
                lifecycleMapper,
                promotionClient,
                mock(OrderPayClient.class),
                mock(OrderThirdPartyService.class),
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK",
                clock
        );
    }

    private OrderUnifiedRequest ticketOrderRequest(String visitDate) {
        return new OrderUnifiedRequest(
                OrderSceneType.TICKET,
                "L1",
                "MINI_PROGRAM",
                "WECHAT",
                List.of(new OrderSelectionItem(
                        "LINE-1",
                        "11060",
                        "11060_standard",
                        "TICKET",
                        1,
                        Map.of("visitDate", visitDate)
                )),
                0L,
                List.of(),
                Map.of(),
                "张三",
                "13800000000",
                ""
        );
    }

    private OrderCatalogMapper.CatalogItemRow ticketCatalogRow(
            String productCode,
            String skuId,
            String dailySaleStartTime,
            String dailySaleEndTime
    ) {
        return new OrderCatalogMapper.CatalogItemRow(
                "INV-" + productCode + "-" + skuId,
                productCode,
                skuId,
                "十周年单人年卡",
                "TICKET",
                "ticket",
                "brand",
                100L,
                1000,
                dailySaleStartTime,
                dailySaleEndTime,
                "{\"productCode\":\"" + productCode + "\",\"skuId\":\"" + skuId + "\",\"skuName\":\"标准票\"}"
        );
    }

    private OrderCatalogMapper.CatalogItemRow packageTicketCatalogRow(
            String productCode,
            String itemName,
            long unitPriceCent,
            String zhiyoubaoGoodsCode
    ) {
        return new OrderCatalogMapper.CatalogItemRow(
                "INV-" + productCode,
                productCode,
                productCode + "_standard",
                itemName,
                "TICKET",
                "doubleDay",
                "brand",
                unitPriceCent,
                1000,
                "00:00",
                "23:59",
                "{\"productCode\":\"" + productCode
                        + "\",\"skuId\":\"" + productCode + "_standard"
                        + "\",\"productType\":\"doubleDay\",\"zhiyoubaoGoodsCode\":\"" + zhiyoubaoGoodsCode + "\"}"
        );
    }

    private TicketProductView familyPackageProductView() {
        List<TicketProductView.PackageItem> items = List.of(
                new TicketProductView.PackageItem(
                        "PKG_ITEM_TICKET_2",
                        "TICKET",
                        "门票",
                        "指定日二日门票（2大1小）",
                        1,
                        72000L,
                        45000L,
                        "成人×2,儿童×1",
                        "乐园主入口",
                        null,
                        List.of(),
                        null,
                        null,
                        null,
                        "ZHIYOUBAO",
                        null,
                        "HKP-PKG-SUMMER-FAM-2D",
                        null,
                        null
                )
        );
        return new TicketProductView(
                "1",
                "HKP-PKG-FAMILY-1088",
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

    private OrderCatalogMapper.CatalogItemRow ticketCatalogRowWithProductType(
            String productCode,
            String skuId,
            String productType,
            String itemName
    ) {
        return new OrderCatalogMapper.CatalogItemRow(
                "INV-" + productCode + "-" + skuId,
                productCode,
                skuId,
                itemName,
                "TICKET",
                "ticket",
                "brand",
                100L,
                1000,
                "00:00",
                "23:59",
                "{\"productCode\":\"" + productCode
                        + "\",\"skuId\":\"" + skuId
                        + "\",\"skuName\":\"标准票\",\"productType\":\"" + productType + "\"}"
        );
    }

    private UnifiedOrderService service(
            OrderLifecycleMapper lifecycleMapper,
            OrderPromotionClient promotionClient,
            OrderThirdPartyService thirdPartyService
    ) {
        return service(lifecycleMapper, promotionClient, mock(OrderPayClient.class), thirdPartyService);
    }

    private UnifiedOrderService service(
            OrderLifecycleMapper lifecycleMapper,
            OrderPromotionClient promotionClient,
            OrderPayClient payClient,
            OrderThirdPartyService thirdPartyService
    ) {
        return new UnifiedOrderService(
                mock(OrderCatalogMapper.class),
                lifecycleMapper,
                promotionClient,
                payClient,
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                true,
                "PARK",
                "PARK",
                DEFAULT_TEST_CLOCK
        );
    }

    private UnifiedOrderService service(
            OrderLifecycleMapper lifecycleMapper,
            OrderPromotionClient promotionClient,
            OrderThirdPartyService thirdPartyService,
            boolean hotelPackageTicketOrderEnabled
    ) {
        return new UnifiedOrderService(
                mock(OrderCatalogMapper.class),
                lifecycleMapper,
                promotionClient,
                mock(OrderPayClient.class),
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                hotelPackageTicketOrderEnabled,
                "PARK",
                "PARK",
                DEFAULT_TEST_CLOCK
        );
    }

    private OrderLifecycleMapper.OrderRow mallOrderRow(
            String orderStatus,
            String fulfillmentStatus,
            String refundStatus,
            OffsetDateTime updatedAt
    ) {
        return mallOrderWithFreightRow(
                orderStatus,
                fulfillmentStatus,
                refundStatus,
                updatedAt,
                6800L,
                0L,
                0L,
                0L,
                6800L
        );
    }

    private OrderLifecycleMapper.OrderRow mallOrderWithFreightRow(
            String orderStatus,
            String fulfillmentStatus,
            String refundStatus,
            OffsetDateTime updatedAt,
            long originalAmountCent,
            long freightAmountCent,
            long discountAmountCent,
            long freightDiscountCent,
            long payableAmountCent
    ) {
        return new OrderLifecycleMapper.OrderRow(
                "MAL202606220001",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "MALL",
                orderStatus,
                "WECHAT",
                "WECHAT",
                "L3",
                originalAmountCent,
                freightAmountCent,
                discountAmountCent,
                freightDiscountCent,
                payableAmountCent,
                "quote-1",
                "promotion-1",
                "[\"CP001\"]",
                "PAY202606220001",
                fulfillmentStatus,
                refundStatus,
                "张三",
                "13800000000",
                "",
                "{}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
    }

    private OrderLifecycleMapper.FulfillmentRow aggregateUnitFulfillment(
            String fulfillmentNo,
            String orderNo,
            String aggregateOrderCode,
            int ticketIndex,
            String fulfillmentStatus,
            int unitUsedNum,
            int groupUsedNum,
            int aggregateQuantity
    ) {
        String localTicketCode = aggregateOrderCode + "-" + ticketIndex;
        return new OrderLifecycleMapper.FulfillmentRow(
                fulfillmentNo,
                orderNo,
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                fulfillmentStatus,
                "ZHIYOUBAO",
                aggregateOrderCode,
                localTicketCode,
                "{\"usedNum\":" + unitUsedNum + ",\"totalNum\":1,\"groupUsedNum\":" + groupUsedNum
                        + ",\"groupTotalNum\":" + aggregateQuantity
                        + ",\"fields\":{\"subOrderCode\":\"" + aggregateOrderCode
                        + "\",\"aggregateQuantity\":\"" + aggregateQuantity
                        + "\",\"ticketIndex\":\"" + ticketIndex
                        + "\",\"usedNum\":\"" + unitUsedNum
                        + "\",\"totalNum\":\"1\",\"groupUsedNum\":\"" + groupUsedNum
                        + "\",\"localTicketCode\":\"" + localTicketCode + "\"},"
                        + "\"callback\":{\"usedNum\":" + groupUsedNum
                        + ",\"totalNum\":" + aggregateQuantity
                        + ",\"fields\":{\"usedNum\":\"" + groupUsedNum
                        + "\",\"totalNum\":\"" + aggregateQuantity + "\"}}}",
                null
        );
    }

    private OrderLifecycleMapper.FulfillmentRow aggregateCallbackFulfillment(
            String fulfillmentNo,
            String orderNo,
            String aggregateOrderCode,
            int ticketIndex,
            String fulfillmentStatus,
            int unitUsedNum,
            String checkBatchNo,
            String processedCheckBatchNos
    ) {
        String localTicketCode = aggregateOrderCode + "-" + ticketIndex;
        return new OrderLifecycleMapper.FulfillmentRow(
                fulfillmentNo,
                orderNo,
                "LINE-1",
                "TICKET",
                "TICKET_CODE",
                fulfillmentStatus,
                "ZHIYOUBAO",
                aggregateOrderCode,
                localTicketCode,
                "{\"usedNum\":" + unitUsedNum + ",\"totalNum\":1,\"groupUsedNum\":1,\"groupTotalNum\":2,"
                        + "\"fields\":{\"subOrderCode\":\"" + aggregateOrderCode
                        + "\",\"aggregateQuantity\":\"2\",\"ticketIndex\":\"" + ticketIndex
                        + "\",\"usedNum\":\"" + unitUsedNum
                        + "\",\"totalNum\":\"1\",\"groupUsedNum\":\"1\",\"localTicketCode\":\""
                        + localTicketCode + "\",\"checkBatchNo\":\"" + checkBatchNo
                        + "\",\"processedCheckBatchNos\":\"" + processedCheckBatchNos + "\"}}",
                null
        );
    }

    private OrderLifecycleMapper.OrderRow ticketOrderRow(
            String orderStatus,
            String fulfillmentStatus,
            String refundStatus,
            OffsetDateTime updatedAt
    ) {
        return ticketOrderRow("TKT202606220001", orderStatus, fulfillmentStatus, refundStatus, updatedAt);
    }

    private OrderLifecycleMapper.OrderRow ticketOrderRow(
            String orderNo,
            String orderStatus,
            String fulfillmentStatus,
            String refundStatus,
            OffsetDateTime updatedAt
    ) {
        return new OrderLifecycleMapper.OrderRow(
                orderNo,
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                orderStatus,
                "WECHAT",
                "WECHAT",
                "L3",
                13600L,
                0L,
                0L,
                0L,
                13600L,
                "quote-1",
                "",
                "[]",
                "PAY202606220001",
                fulfillmentStatus,
                refundStatus,
                "张三",
                "13800000000",
                "",
                "{\"idCard\":\"310123199001015678\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
    }

    private OrderLifecycleMapper.OrderRow legacyImportedOrderRow(OffsetDateTime updatedAt) {
        return new OrderLifecycleMapper.OrderRow(
                "KT157475",
                "LP00435193",
                "WECHAT",
                "LEGACY_IMPORT",
                "LEGACY:LP00435193",
                "TICKET",
                "FULFILLED",
                "OFFLINE",
                "OFFLINE_LEGACY_IMPORT",
                "L1",
                43100L,
                0L,
                0L,
                0L,
                43100L,
                null,
                null,
                "[]",
                null,
                "FULFILLED",
                "NONE",
                "微信用户",
                "13800000000",
                "老系统消费记录导入",
                "{\"legacyImported\":true,\"legacyOrderNo\":\"KT157475\",\"legacyMemberNo\":\"LP00435193\"}",
                updatedAt,
                updatedAt.minusHours(1),
                updatedAt
        );
    }

    private OrderLifecycleMapper.OrderRow zeroPayTicketOrderRow(
            String orderNo,
            String orderStatus,
            String fulfillmentStatus,
            OffsetDateTime paidAt
    ) {
        return zeroPayTicketOrderRow(
                orderNo,
                orderStatus,
                fulfillmentStatus,
                paidAt,
                paidAt == null ? "" : "BYPASS_ZERO2026062814190000000000"
        );
    }

    private OrderLifecycleMapper.OrderRow zeroPayTicketOrderRow(
            String orderNo,
            String orderStatus,
            String fulfillmentStatus,
            OffsetDateTime paidAt,
            String payNo
    ) {
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 28, 14, 19, 0, 0, ZoneOffset.ofHours(8));
        return new OrderLifecycleMapper.OrderRow(
                orderNo,
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "TICKET",
                orderStatus,
                "WECHAT",
                "MINI_PROGRAM",
                "L1",
                1L,
                0L,
                1L,
                0L,
                0L,
                "QUOTE-ZERO-PAY",
                "PROMO-ZERO-PAY",
                "[\"COUPON-001\"]",
                payNo,
                fulfillmentStatus,
                "NONE",
                "张三",
                "13800000000",
                "",
                "{\"idCard\":\"310123199001015678\"}",
                paidAt,
                updatedAt.minusMinutes(1),
                updatedAt
        );
    }

    private OrderLifecycleMapper.FulfillmentRow zhiyoubaoFulfillment(
            String fulfillmentNo,
            String subOrderCode,
            int ticketIndex
    ) {
        return zhiyoubaoFulfillment(fulfillmentNo, subOrderCode, null, ticketIndex);
    }

    private OrderLifecycleMapper.FulfillmentRow zhiyoubaoFulfillment(
            String fulfillmentNo,
            String subOrderCode,
            String parentOrderCode,
            int ticketIndex
    ) {
        return new OrderLifecycleMapper.FulfillmentRow(
                fulfillmentNo,
                "TKT202606220001",
                subOrderCode,
                "TICKET",
                "TICKET_CODE",
                "WAIT_USE",
                "ZHIYOUBAO",
                subOrderCode,
                subOrderCode,
                """
                        {"fields":{"orderCode":"%s","subOrderCode":"%s","ticketCode":"%s","voucherCode":"%s","totalNum":"1","usedNum":"0"},"ticketIndex":%d}
                        """.formatted(parentOrderCode == null ? "" : parentOrderCode,
                        subOrderCode, subOrderCode, subOrderCode, ticketIndex),
                null
        );
    }

    private OrderLifecycleMapper.OrderItemRow zhiyoubaoTicketItem() {
        return zhiyoubaoTicketItem(
                "LINE-1",
                "11156",
                "双日票",
                "ticket",
                "PST20141126001196"
        );
    }

    private OrderLifecycleMapper.OrderItemRow zhiyoubaoTicketItem(
            String lineNo,
            String productCode,
            String productName,
            String productType,
            String goodsCode
    ) {
        return new OrderLifecycleMapper.OrderItemRow(
                lineNo,
                productCode,
                "TICKET",
                productName,
                "ticket",
                "brand",
                13600L,
                1,
                13600L,
                "{\"visitDate\":\"2026-07-14\",\"productCode\":\"%s\",\"productType\":\"%s\",\"zhiyoubaoGoodsCode\":\"%s\"}"
                        .formatted(productCode, productType, goodsCode)
        );
    }

    private OrderLifecycleMapper.OrderItemRow annualCardOrderItem() {
        return new OrderLifecycleMapper.OrderItemRow(
                "LINE-ANNUAL-1",
                "11062",
                "TICKET",
                "十周年三人年卡",
                "annualPass",
                "brand",
                4312L,
                1,
                4312L,
                "{\"fulfillmentType\":\"ANNUAL_CARD_ASSET\",\"productType\":\"annualPass\",\"categorySection\":\"annualPass\"}"
        );
    }

    private OrderLifecycleMapper.OrderRow hotelOrderRow(
            String orderStatus,
            String fulfillmentStatus,
            String refundStatus,
            OffsetDateTime updatedAt
    ) {
        return new OrderLifecycleMapper.OrderRow(
                "HTL202606220001",
                "external-user-1",
                "WECHAT",
                "wx-test",
                "openid-test",
                "HOTEL",
                orderStatus,
                "WECHAT",
                "WECHAT",
                "L3",
                100L,
                0L,
                0L,
                0L,
                100L,
                "quote-1",
                "promotion-1",
                "[]",
                "PAY202606220001",
                fulfillmentStatus,
                refundStatus,
                "张三",
                "13800000000",
                "",
                "{\"hotelName\":\"Hello Kitty Park 主题度假酒店\"}",
                updatedAt.minusMinutes(10),
                updatedAt.minusHours(1),
                updatedAt
        );
    }
}
