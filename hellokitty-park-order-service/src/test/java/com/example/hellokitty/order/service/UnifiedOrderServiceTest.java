package com.example.hellokitty.order.service;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderConfirmReceiveRequest;
import com.example.hellokitty.common.order.OrderConfirmReceiveResponse;
import com.example.hellokitty.common.order.OrderOperationResponse;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.common.order.OrderStatusSnapshotView;
import com.example.hellokitty.order.dto.OrderPaymentPaidMessage;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoOrderStatusCallbackRequest;
import com.example.hellokitty.order.client.OrderPayClient;
import com.example.hellokitty.order.client.OrderPromotionClient;
import com.example.hellokitty.order.mapper.OrderCatalogMapper;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnifiedOrderServiceTest {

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
                "TICKET",
                "WAIT_USE",
                "WECHAT",
                "WECHAT",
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
                "HOTEL",
                "PENDING_PAYMENT",
                "WECHAT",
                "WECHAT",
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

        when(lifecycleMapper.countUserOrders("external-user-1", "HOTEL")).thenReturn(1L);
        when(lifecycleMapper.findUserOrderNos("external-user-1", "HOTEL", 20, 0))
                .thenReturn(List.of("HTL202606220001"));
        when(lifecycleMapper.findOrder("external-user-1", "HTL202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("HTL202606220001")).thenReturn(List.of());

        assertThat(service.list("external-user-1", "HOTEL", 1, 20).list())
                .singleElement()
                .extracting(order -> order.selectedCouponNos())
                .isEqualTo(List.of("CP001"));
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
                request.ticketOrders().size() == 2
                        && request.ticketOrders().stream().allMatch(ticket -> ticket.quantity() == 1)
                        && request.ticketOrders().get(0).orderCode().equals("TKT202606220001-LINE-1-1")
                        && request.ticketOrders().get(1).orderCode().equals("TKT202606220001-LINE-1-2")
        ));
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
                "PARK",
                "PARK"
        );
        OffsetDateTime paidAt = OffsetDateTime.of(2026, 6, 22, 13, 15, 26, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = new OrderLifecycleMapper.OrderRow(
                "TKT202606221259444A3BD06F",
                "ob7513ehZvREFvnwKYzabnc3168k",
                "TICKET",
                "PAYING",
                "WECHAT",
                "WECHAT",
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
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of("payRefundNo", "PR202606220001")));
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
        verify(promotionClient).refundReturnCoupons(any());
        verify(promotionClient, never()).release(any());
    }

    @Test
    void refundShouldBatchReturnEachZhiyoubaoVoucherForMultiTicketOrder() {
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
                "PARK",
                "PARK"
        );
        OffsetDateTime updatedAt = OffsetDateTime.of(2026, 6, 23, 2, 50, 0, 0, ZoneOffset.ofHours(8));
        OrderLifecycleMapper.OrderRow row = ticketOrderRow("WAIT_USE", "WAIT_USE", "NONE", updatedAt);
        OrderLifecycleMapper.OrderItemRow item = new OrderLifecycleMapper.OrderItemRow(
                "1",
                "11150",
                "TICKET",
                "六月当日成人票（2026）",
                "ticket",
                "brand",
                1L,
                2,
                2L,
                "{\"visitDate\":\"2026-06-24\",\"zhiyoubaoGoodsCode\":\"PST20141126001196\"}"
        );
        OrderLifecycleMapper.FulfillmentRow firstVoucher = zhiyoubaoFulfillment("FF-1", "TKT202606220001-1-1", 1);
        OrderLifecycleMapper.FulfillmentRow secondVoucher = zhiyoubaoFulfillment("FF-2", "TKT202606220001-1-2", 2);

        when(lifecycleMapper.findOrderForUpdate("TKT202606220001")).thenReturn(row);
        when(lifecycleMapper.findOrderItems("TKT202606220001")).thenReturn(List.of(item));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(firstVoucher, secondVoucher));
        when(lifecycleMapper.findFulfillments("TKT202606220001", "TICKET", null))
                .thenReturn(List.of(firstVoucher, secondVoucher));
        when(thirdPartyService.batchReturnZhiyoubaoTickets(any())).thenReturn(new ZhiyoubaoGatewayResponse(
                "BATCH_RETURN_TICKET_NUM_NEW_RES",
                "0",
                "成功",
                "",
                Map.of("retreatBatchNo", "RB202606230001")
        ));
        when(payClient.refund(any())).thenReturn(ApiResponse.ok(Map.of("payRefundNo", "PR202606230001")));

        OrderOperationResponse response = service.refund(
                "external-user-1",
                "TKT202606220001",
                new OrderRefundRequest(null, List.of(), "用户申请退款")
        );

        assertThat(response.status()).isEqualTo("REFUNDED");
        verify(thirdPartyService).batchReturnZhiyoubaoTickets(argThat(request ->
                request.size() == 2
                        && request.get(0).orderCode().equals("TKT202606220001-1-1")
                        && request.get(0).returnNum() == 1
                        && request.get(1).orderCode().equals("TKT202606220001-1-2")
                        && request.get(1).returnNum() == 1
        ));
        verify(thirdPartyService, never()).returnZhiyoubaoTicket(any());
        verify(lifecycleMapper, times(2)).updateFulfillmentFromCallback(
                any(String.class),
                eq("REFUNDED"),
                any(String.class),
                any(String.class),
                eq(null)
        );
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

    private UnifiedOrderService service(OrderLifecycleMapper lifecycleMapper) {
        return service(lifecycleMapper, mock(OrderPromotionClient.class), mock(OrderThirdPartyService.class));
    }

    private UnifiedOrderService service(
            OrderLifecycleMapper lifecycleMapper,
            OrderPromotionClient promotionClient,
            OrderThirdPartyService thirdPartyService
    ) {
        return new UnifiedOrderService(
                mock(OrderCatalogMapper.class),
                lifecycleMapper,
                promotionClient,
                mock(OrderPayClient.class),
                thirdPartyService,
                JsonMapper.builder().findAndAddModules().build(),
                "",
                "PARK",
                "PARK"
        );
    }

    private OrderLifecycleMapper.OrderRow mallOrderRow(
            String orderStatus,
            String fulfillmentStatus,
            String refundStatus,
            OffsetDateTime updatedAt
    ) {
        return new OrderLifecycleMapper.OrderRow(
                "MAL202606220001",
                "external-user-1",
                "MALL",
                orderStatus,
                "WECHAT",
                "WECHAT",
                6800L,
                0L,
                0L,
                0L,
                6800L,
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

    private OrderLifecycleMapper.OrderRow ticketOrderRow(
            String orderStatus,
            String fulfillmentStatus,
            String refundStatus,
            OffsetDateTime updatedAt
    ) {
        return new OrderLifecycleMapper.OrderRow(
                "TKT202606220001",
                "external-user-1",
                "TICKET",
                orderStatus,
                "WECHAT",
                "WECHAT",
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

    private OrderLifecycleMapper.FulfillmentRow zhiyoubaoFulfillment(
            String fulfillmentNo,
            String subOrderCode,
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
                        {"fields":{"subOrderCode":"%s","ticketCode":"%s","voucherCode":"%s","totalNum":"1","usedNum":"0"},"ticketIndex":%d}
                        """.formatted(subOrderCode, subOrderCode, subOrderCode, ticketIndex),
                null
        );
    }
}
