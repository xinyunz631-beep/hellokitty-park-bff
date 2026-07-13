package com.example.hellokitty.order.service;

import com.example.hellokitty.common.order.OrderAutoRefundResult;
import com.example.hellokitty.common.order.OrderRefundRequest;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderAutoRefundServiceTest {

    @Test
    void autoRefundShouldSkipZhiyoubaoOrderWhenAlreadyVerified() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        OrderAutoRefundService service = new OrderAutoRefundService(lifecycleMapper, unifiedOrderService);
        LocalDate targetDate = LocalDate.of(2026, 7, 10);
        String orderNo = "TKT2026071116131648385222B";
        when(lifecycleMapper.findAutoRefundableTicketOrderNos(targetDate, 100)).thenReturn(List.of(orderNo));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(zhiyoubaoFulfillment(orderNo)));
        when(unifiedOrderService.syncZhiyoubaoCheckStatus(orderNo)).thenReturn(new ZhiyoubaoGatewayResponse(
                "QUERY_ORDER_RES",
                "0",
                "成功",
                "",
                Map.of("alreadyCheckNum", "1", "needCheckNum", "1")
        ));

        OrderAutoRefundResult result = service.autoRefundUnverifiedTickets(targetDate, 100);

        assertThat(result.candidateCount()).isEqualTo(1);
        assertThat(result.successCount()).isZero();
        assertThat(result.failedCount()).isEqualTo(1);
        assertThat(result.failures()).singleElement().satisfies(failure -> {
            assertThat(failure.orderNo()).isEqualTo(orderNo);
            assertThat(failure.code()).isEqualTo("ORDER_ZHIYOUBAO_ALREADY_VERIFIED");
        });
        verify(unifiedOrderService, never()).refundSystem(
                eq(orderNo),
                any(OrderRefundRequest.class),
                eq("xxl-job")
        );
    }

    @Test
    void autoRefundShouldSkipZhiyoubaoOrderWhenStatusQueryFails() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        OrderAutoRefundService service = new OrderAutoRefundService(lifecycleMapper, unifiedOrderService);
        LocalDate targetDate = LocalDate.of(2026, 7, 10);
        String orderNo = "TKT202607111627217229J2229";
        when(lifecycleMapper.findAutoRefundableTicketOrderNos(targetDate, 100)).thenReturn(List.of(orderNo));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO"))
                .thenReturn(List.of(zhiyoubaoFulfillment(orderNo)));
        when(unifiedOrderService.syncZhiyoubaoCheckStatus(orderNo)).thenReturn(new ZhiyoubaoGatewayResponse(
                "QUERY_ORDER_RES",
                "6",
                "智游宝查询失败",
                "",
                Map.of()
        ));

        OrderAutoRefundResult result = service.autoRefundUnverifiedTickets(targetDate, 100);

        assertThat(result.candidateCount()).isEqualTo(1);
        assertThat(result.successCount()).isZero();
        assertThat(result.failedCount()).isEqualTo(1);
        assertThat(result.failures()).singleElement().satisfies(failure -> {
            assertThat(failure.orderNo()).isEqualTo(orderNo);
            assertThat(failure.code()).isEqualTo("ORDER_ZHIYOUBAO_STATUS_QUERY_FAILED");
        });
        verify(unifiedOrderService, never()).refundSystem(
                eq(orderNo),
                any(OrderRefundRequest.class),
                eq("xxl-job")
        );
    }

    @Test
    void autoRefundShouldRefundLocalTicketWithoutZhiyoubaoQuery() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        OrderAutoRefundService service = new OrderAutoRefundService(lifecycleMapper, unifiedOrderService);
        LocalDate targetDate = LocalDate.of(2026, 7, 10);
        String orderNo = "TKT20260711170000111LOCAL";
        when(lifecycleMapper.findAutoRefundableTicketOrderNos(targetDate, 100)).thenReturn(List.of(orderNo));
        when(lifecycleMapper.findFulfillments(orderNo, "TICKET", "ZHIYOUBAO")).thenReturn(List.of());

        OrderAutoRefundResult result = service.autoRefundUnverifiedTickets(targetDate, 100);

        assertThat(result.candidateCount()).isEqualTo(1);
        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failedCount()).isZero();
        assertThat(result.refundedOrderNos()).containsExactly(orderNo);
        verify(unifiedOrderService, never()).syncZhiyoubaoCheckStatus(orderNo);
        verify(unifiedOrderService).refundSystem(
                eq(orderNo),
                any(OrderRefundRequest.class),
                eq("xxl-job")
        );
    }

    private OrderLifecycleMapper.FulfillmentRow zhiyoubaoFulfillment(String orderNo) {
        return new OrderLifecycleMapper.FulfillmentRow(
                "FUL202607110001",
                orderNo,
                "TKT_SUB_001",
                "TICKET",
                "ZHIYOUBAO",
                "SUCCESS",
                "ZHIYOUBAO",
                orderNo,
                "VOUCHER001",
                "{\"fields\":{\"alreadyCheckNum\":\"0\"}}",
                null
        );
    }
}
