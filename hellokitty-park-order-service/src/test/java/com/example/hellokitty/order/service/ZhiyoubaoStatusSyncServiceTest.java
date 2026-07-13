package com.example.hellokitty.order.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.order.ZhiyoubaoStatusSyncResult;
import com.example.hellokitty.order.dto.thirdparty.zhiyoubao.ZhiyoubaoGatewayResponse;
import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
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
        when(lifecycleMapper.findZhiyoubaoStatusSyncCandidateOrderNos(100)).thenReturn(List.of(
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

        ZhiyoubaoStatusSyncResult result = service.syncPendingOrders(100);

        assertThat(result.candidateCount()).isEqualTo(2);
        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failedCount()).isEqualTo(1);
        assertThat(result.syncedOrderNos()).containsExactly("TKT2026071116131648385222B");
        assertThat(result.failures()).singleElement().satisfies(failure -> {
            assertThat(failure.orderNo()).isEqualTo("TKT202607111627217229J2229");
            assertThat(failure.code()).isEqualTo("ORDER_ZHIYOUBAO_QUERY_FAILED");
        });
        verify(lifecycleMapper).findZhiyoubaoStatusSyncCandidateOrderNos(100);
    }

    @Test
    void syncPendingOrdersShouldClampLimitToOneThousand() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        UnifiedOrderService unifiedOrderService = mock(UnifiedOrderService.class);
        ZhiyoubaoStatusSyncService service = new ZhiyoubaoStatusSyncService(
                lifecycleMapper,
                unifiedOrderService
        );
        when(lifecycleMapper.findZhiyoubaoStatusSyncCandidateOrderNos(1000)).thenReturn(List.of());

        ZhiyoubaoStatusSyncResult result = service.syncPendingOrders(5000);

        assertThat(result.candidateCount()).isZero();
        verify(lifecycleMapper).findZhiyoubaoStatusSyncCandidateOrderNos(1000);
    }
}
