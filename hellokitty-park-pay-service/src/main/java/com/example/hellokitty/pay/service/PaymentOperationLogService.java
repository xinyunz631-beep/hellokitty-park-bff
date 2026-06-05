package com.example.hellokitty.pay.service;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentOperationLog;
import com.example.hellokitty.pay.domain.PaymentOperationStatus;
import com.example.hellokitty.pay.domain.PaymentOperationType;
import com.example.hellokitty.pay.domain.PaymentStatus;
import com.example.hellokitty.pay.mapper.PaymentOperationLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

/**
 * 支付操作留痕服务，独立事务写入，避免主流程回滚导致审计记录丢失。
 */
@Service
public class PaymentOperationLogService {

    private static final Logger log = LoggerFactory.getLogger(PaymentOperationLogService.class);

    private final PaymentOperationLogMapper paymentOperationLogMapper;

    public PaymentOperationLogService(PaymentOperationLogMapper paymentOperationLogMapper) {
        this.paymentOperationLogMapper = paymentOperationLogMapper;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(
            String payNo,
            String orderNo,
            PaymentChannel channel,
            PaymentOperationType operationType,
            PaymentOperationStatus operationStatus,
            PaymentStatus paymentStatus,
            String channelTradeNo,
            Long amountCent,
            String requestPayload,
            String responsePayload,
            RuntimeException exception,
            long startedAtNanos
    ) {
        try {
            PaymentOperationLog record = new PaymentOperationLog();
            record.setPayNo(payNo);
            record.setOrderNo(orderNo);
            record.setChannel(channel);
            record.setOperationType(operationType);
            record.setOperationStatus(operationStatus);
            record.setPaymentStatus(paymentStatus);
            record.setChannelTradeNo(channelTradeNo);
            record.setAmountCent(amountCent);
            record.setRequestPayload(requestPayload);
            record.setResponsePayload(responsePayload);
            record.setDurationMs(elapsedMillis(startedAtNanos));
            if (exception != null) {
                record.setErrorCode(errorCode(exception));
                record.setErrorMessage(errorMessage(exception));
            }
            paymentOperationLogMapper.insert(record);
        } catch (RuntimeException logException) {
            log.warn("支付操作留痕写入失败 payNo={} operationType={}", payNo, operationType, logException);
        }
    }

    private long elapsedMillis(long startedAtNanos) {
        if (startedAtNanos <= 0L) {
            return 0L;
        }
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAtNanos);
    }

    private String errorCode(RuntimeException exception) {
        if (exception instanceof BizException bizException) {
            return bizException.code();
        }
        return exception.getClass().getSimpleName();
    }

    private String errorMessage(RuntimeException exception) {
        String message = exception.getMessage();
        if (message == null || message.length() <= 512) {
            return message;
        }
        return message.substring(0, 512);
    }
}
