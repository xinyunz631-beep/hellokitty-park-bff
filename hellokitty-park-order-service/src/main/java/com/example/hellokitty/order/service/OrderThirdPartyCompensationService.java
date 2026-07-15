package com.example.hellokitty.order.service;

import com.example.hellokitty.order.mapper.OrderLifecycleMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Service
public class OrderThirdPartyCompensationService {

    private final OrderLifecycleMapper lifecycleMapper;

    public OrderThirdPartyCompensationService(OrderLifecycleMapper lifecycleMapper) {
        this.lifecycleMapper = lifecycleMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(CompensationRecord record) {
        lifecycleMapper.insertThirdPartyCompensation(
                record.compensationNo(),
                record.orderNo(),
                record.sceneType(),
                record.vendor(),
                record.operation(),
                record.businessNo(),
                record.requestPayload(),
                record.responsePayload(),
                record.errorMessage(),
                record.nextRetryAt()
        );
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordStatusEvent(StatusEventRecord record) {
        lifecycleMapper.insertStatusEvent(
                record.orderNo(),
                record.eventType(),
                record.fromStatus(),
                record.toStatus(),
                record.operatorType(),
                record.operatorId(),
                record.eventPayload()
        );
    }

    public record CompensationRecord(
            String compensationNo,
            String orderNo,
            String sceneType,
            String vendor,
            String operation,
            String businessNo,
            String requestPayload,
            String responsePayload,
            String errorMessage,
            OffsetDateTime nextRetryAt
    ) {
    }

    public record StatusEventRecord(
            String orderNo,
            String eventType,
            String fromStatus,
            String toStatus,
            String operatorType,
            String operatorId,
            String eventPayload
    ) {
    }
}
