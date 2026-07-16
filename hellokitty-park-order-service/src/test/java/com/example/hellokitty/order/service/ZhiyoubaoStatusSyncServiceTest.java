package com.example.hellokitty.order.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncResult;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ZhiyoubaoStatusSyncServiceTest {

    @Test
    void syncPendingOrdersShouldContinueAfterSingleOrderFailure() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        ZhiyoubaoStatusSyncService service = new ZhiyoubaoStatusSyncService(
                lifecycleMapper,
                unifiedOrderService
        );
        LocalDate startDate = LocalDate.of(2026, 7, 10);
        LocalDate endDate = LocalDate.of(2026, 7, 11);
        when(lifecycleMapper.findZhiyoubaoStatusSyncCandidateOrderNos(startDate, endDate, 100)).thenReturn(List.of(
                "TKT2026071116131648385222B",
                "TKT202607111627217229J2229"
        ));
        when(unifiedOrderService.syncZhiyoubaoCheckStatus("TKT2026071116131648385222B"))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "QUERY_ORDER_RES",
                        "0",
                        "成功",
                        "",
                        Map.of("quantity", "1", "alreadyCheckNum", "1", "returnNum", "0")
                ));
        when(unifiedOrderService.syncZhiyoubaoCheckStatus("TKT202607111627217229J2229"))
                .thenThrow(new BizException("ORDER_ZHIYOUBAO_QUERY_FAILED", "智游宝查询失败"));

        ZhiyoubaoStatusSyncResult result = service.syncPendingOrders(startDate, endDate, 100);

        assertThat(result.startDate()).isEqualTo(startDate);
        assertThat(result.endDate()).isEqualTo(endDate);
        assertThat(result.candidateCount()).isEqualTo(2);
        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failedCount()).isEqualTo(1);
        assertThat(result.syncedOrderNos()).containsExactly("TKT2026071116131648385222B");
        assertThat(result.syncedOrders()).singleElement().satisfies(order -> {
            assertThat(order.orderNo()).isEqualTo("TKT2026071116131648385222B");
            assertThat(order.verificationStatus()).isEqualTo("VERIFIED");
            assertThat(order.verificationStatusDisplay()).isEqualTo("已核销");
            assertThat(order.usedNum()).isEqualTo(1);
            assertThat(order.totalNum()).isEqualTo(1);
            assertThat(order.returnNum()).isZero();
        });
        assertThat(result.failures()).singleElement().satisfies(failure -> {
            assertThat(failure.orderNo()).isEqualTo("TKT202607111627217229J2229");
            assertThat(failure.code()).isEqualTo("ORDER_ZHIYOUBAO_QUERY_FAILED");
        });
        verify(lifecycleMapper).findZhiyoubaoStatusSyncCandidateOrderNos(startDate, endDate, 100);
    }

    @Test
    void syncPendingOrdersShouldDistinguishUnverifiedPartiallyVerifiedAndRefundedOrders() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        ZhiyoubaoStatusSyncService service = new ZhiyoubaoStatusSyncService(
                lifecycleMapper,
                unifiedOrderService
        );
        LocalDate targetDate = LocalDate.of(2026, 7, 15);
        List<String> orderNos = List.of(
                "TKT2026071510344487785222R",
                "TKT2026071516084214885222C",
                "TKT2026071516253274685222K"
        );
        when(lifecycleMapper.findZhiyoubaoStatusSyncCandidateOrderNos(targetDate, targetDate, 100))
                .thenReturn(orderNos);
        when(unifiedOrderService.syncZhiyoubaoCheckStatus(orderNos.get(0)))
                .thenReturn(successResponse(Map.of("quantity", "2", "alreadyCheckNum", "0", "returnNum", "0")));
        when(unifiedOrderService.syncZhiyoubaoCheckStatus(orderNos.get(1)))
                .thenReturn(new ZhiyoubaoGatewayResponse(
                        "QUERY_ORDER_RES",
                        "0",
                        "成功",
                        "",
                        Map.of("quantity", "2", "alreadyCheckNum", "1", "returnNum", "0"),
                        List.of(),
                        List.of(
                                Map.of("quantity", "1", "alreadyCheckNum", "1", "returnNum", "0"),
                                Map.of("quantity", "1", "alreadyCheckNum", "0", "returnNum", "0")
                        )
                ));
        when(unifiedOrderService.syncZhiyoubaoCheckStatus(orderNos.get(2)))
                .thenReturn(successResponse(Map.of("quantity", "1", "alreadyCheckNum", "0", "returnNum", "1")));

        ZhiyoubaoStatusSyncResult result = service.syncPendingOrders(targetDate, targetDate, 100);

        assertThat(result.syncedOrders())
                .extracting(order -> order.verificationStatusDisplay())
                .containsExactly("未核销", "部分核销", "已退票");
        assertThat(result.syncedOrders().get(1).usedNum()).isEqualTo(1);
        assertThat(result.syncedOrders().get(1).totalNum()).isEqualTo(2);
    }

    @Test
    void syncPendingOrdersShouldClampLimitToOneThousand() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        ZhiyoubaoStatusSyncService service = new ZhiyoubaoStatusSyncService(
                lifecycleMapper,
                unifiedOrderService
        );
        LocalDate targetDate = LocalDate.of(2026, 7, 10);
        when(lifecycleMapper.findZhiyoubaoStatusSyncCandidateOrderNos(targetDate, targetDate, 1000))
                .thenReturn(List.of());

        ZhiyoubaoStatusSyncResult result = service.syncPendingOrders(targetDate, null, 5000);

        assertThat(result.candidateCount()).isZero();
        verify(lifecycleMapper).findZhiyoubaoStatusSyncCandidateOrderNos(targetDate, targetDate, 1000);
    }

    @Test
    void syncPendingOrdersShouldDefaultToYesterday() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        ZhiyoubaoStatusSyncService service = new ZhiyoubaoStatusSyncService(
                lifecycleMapper,
                unifiedOrderService
        );
        LocalDate yesterday = LocalDate.now().minusDays(1);
        when(lifecycleMapper.findZhiyoubaoStatusSyncCandidateOrderNos(yesterday, yesterday, 100))
                .thenReturn(List.of());

        ZhiyoubaoStatusSyncResult result = service.syncPendingOrders(null, null, 0);

        assertThat(result.startDate()).isEqualTo(yesterday);
        assertThat(result.endDate()).isEqualTo(yesterday);
        verify(lifecycleMapper).findZhiyoubaoStatusSyncCandidateOrderNos(yesterday, yesterday, 100);
    }

    @Test
    void syncPendingOrdersShouldRejectReversedDateRange() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        ZhiyoubaoStatusSyncService service = new ZhiyoubaoStatusSyncService(
                lifecycleMapper,
                unifiedOrderService
        );

        assertThatThrownBy(() -> service.syncPendingOrders(
                LocalDate.of(2026, 7, 11),
                LocalDate.of(2026, 7, 10),
                100
        )).isInstanceOf(BizException.class)
                .hasMessage("结束日期不能早于开始日期");
    }

    private ZhiyoubaoGatewayResponse successResponse(Map<String, String> fields) {
        return new ZhiyoubaoGatewayResponse("QUERY_ORDER_RES", "0", "成功", "", fields);
    }
}
