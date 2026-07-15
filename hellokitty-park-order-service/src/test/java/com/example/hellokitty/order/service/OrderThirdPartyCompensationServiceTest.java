package com.example.hellokitty.order.service;

import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class OrderThirdPartyCompensationServiceTest {

    @Test
    void recordShouldPersistCompensationAndStatusEvent() {
        OrderLifecycleMapper lifecycleMapper = mock(OrderLifecycleMapper.class);
        OrderThirdPartyCompensationService service = new OrderThirdPartyCompensationService(lifecycleMapper);
        OffsetDateTime nextRetryAt = OffsetDateTime.parse("2026-07-15T17:20:00+08:00");

        service.record(new OrderThirdPartyCompensationService.CompensationRecord(
                "CP-001",
                "TKT-001",
                "TICKET",
                "ZHIYOUBAO",
                "zhiyoubao.returnTicket",
                "RF-001",
                "{\"orderNo\":\"TKT-001\"}",
                "{\"status\":\"REJECTED\"}",
                "智游宝退票失败",
                nextRetryAt
        ));

        verify(lifecycleMapper).insertThirdPartyCompensation(
                "CP-001",
                "TKT-001",
                "TICKET",
                "ZHIYOUBAO",
                "zhiyoubao.returnTicket",
                "RF-001",
                "{\"orderNo\":\"TKT-001\"}",
                "{\"status\":\"REJECTED\"}",
                "智游宝退票失败",
                nextRetryAt
        );

        service.recordStatusEvent(new OrderThirdPartyCompensationService.StatusEventRecord(
                "TKT-001",
                "ZHIYOUBAO_REFUND_COMPENSATION_REQUIRED",
                "WAIT_USE",
                "WAIT_USE",
                "SYSTEM",
                "order-service",
                "{\"refundNo\":\"RF-001\"}"
        ));
        verify(lifecycleMapper).insertStatusEvent(
                "TKT-001",
                "ZHIYOUBAO_REFUND_COMPENSATION_REQUIRED",
                "WAIT_USE",
                "WAIT_USE",
                "SYSTEM",
                "order-service",
                "{\"refundNo\":\"RF-001\"}"
        );
    }
}
