package com.example.hellokitty.order.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.OrderConfirmReceiveRequest;
import com.example.hellokitty.common.order.OrderConfirmReceiveResponse;
import com.example.hellokitty.common.order.OrderStatusSnapshotView;
import com.example.hellokitty.order.client.OrderPayClient;
import com.example.hellokitty.order.client.OrderPromotionClient;
import com.example.hellokitty.order.mapper.OrderCatalogMapper;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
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

    private UnifiedOrderService service(OrderLifecycleMapper lifecycleMapper) {
        return new UnifiedOrderService(
                mock(OrderCatalogMapper.class),
                lifecycleMapper,
                mock(OrderPromotionClient.class),
                mock(OrderPayClient.class),
                mock(OrderThirdPartyService.class),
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
}
