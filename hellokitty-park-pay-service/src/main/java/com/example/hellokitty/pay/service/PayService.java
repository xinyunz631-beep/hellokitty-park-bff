package com.example.hellokitty.pay.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentOperationStatus;
import com.example.hellokitty.pay.domain.PaymentOperationType;
import com.example.hellokitty.pay.domain.PaymentRecord;
import com.example.hellokitty.pay.domain.PaymentStatus;
import com.example.hellokitty.pay.dto.PaymentCallbackResult;
import com.example.hellokitty.pay.dto.PaymentNotifyMessage;
import com.example.hellokitty.pay.dto.PaymentQueryResult;
import com.example.hellokitty.pay.dto.PaymentStatusResponse;
import com.example.hellokitty.pay.dto.PrepayRequest;
import com.example.hellokitty.pay.dto.PrepayResponse;
import com.example.hellokitty.pay.mapper.PaymentRecordMapper;
import com.example.hellokitty.pay.mq.OrderPaymentPublisher;
import com.example.hellokitty.pay.provider.ChannelPrepayResult;
import com.example.hellokitty.pay.provider.PaymentProvider;
import com.example.hellokitty.pay.provider.PaymentProviderRouter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 支付业务入口，由 BFF 通过内部 HTTP 调用。
 */
@Service
public class PayService {

    private static final Logger log = LoggerFactory.getLogger(PayService.class);

    private final PaymentRecordMapper paymentRecordMapper;

    private final PaymentProviderRouter providerRouter;

    private final OrderPaymentPublisher orderPaymentPublisher;

    private final PaymentOperationLogService paymentOperationLogService;

    private final ObjectMapper objectMapper;

    public PayService(
            PaymentRecordMapper paymentRecordMapper,
            PaymentProviderRouter providerRouter,
            OrderPaymentPublisher orderPaymentPublisher,
            PaymentOperationLogService paymentOperationLogService,
            ObjectMapper objectMapper
    ) {
        this.paymentRecordMapper = paymentRecordMapper;
        this.providerRouter = providerRouter;
        this.orderPaymentPublisher = orderPaymentPublisher;
        this.paymentOperationLogService = paymentOperationLogService;
        this.objectMapper = objectMapper;
    }

    /**
     * 返回用于聚合检查的轻量模块状态。
     */
    @RateLimited(resource = "pay-service-status")
    public ModuleStatus status() {
        return new ModuleStatus("hellokitty-park-pay-service", "UP");
    }

    /**
     * 创建本地支付流水，并向微信或支付宝发起预支付。
     */
    @Transactional
    public PrepayResponse prepay(PrepayRequest request) {
        long startedAtNanos = System.nanoTime();
        String payNo = nextPayNo();
        String requestPayload = toJson(prepayRequestPayload(payNo, request));
        log.info(
                "创建预支付单 payNo={} orderNo={} channel={} amountCent={}",
                payNo,
                request.orderNo(),
                request.channel(),
                request.amountCent()
        );
        PaymentRecord record = new PaymentRecord();
        record.setPayNo(payNo);
        record.setOrderNo(request.orderNo());
        record.setChannel(request.channel());
        record.setSubject(request.subject());
        record.setDescription(request.description());
        record.setAmountCent(request.amountCent());
        record.setCurrency("CNY");
        record.setUserUuid(request.userUuid());
        record.setChannelOpenId(resolveChannelOpenId(request));
        record.setPayerId(resolveChannelOpenId(request));
        record.setStatus(PaymentStatus.INIT);
        record.setRequestPayload(requestPayload);
        paymentRecordMapper.insert(record);

        PaymentProvider provider = providerRouter.get(request.channel());
        try {
            ChannelPrepayResult result = provider.prepay(record);
            String paymentParams = toJson(result.paymentParams());
            markPrepay(payNo, result.channelTradeNo(), result.channelPrepayId(), paymentParams);
            paymentOperationLogService.record(
                    payNo,
                    request.orderNo(),
                    request.channel(),
                    PaymentOperationType.PREPAY,
                    PaymentOperationStatus.SUCCESS,
                    PaymentStatus.PAYING,
                    result.channelTradeNo(),
                    request.amountCent(),
                    requestPayload,
                    toJson(prepayResponsePayload(result)),
                    null,
                    startedAtNanos
            );
            log.info("预支付单创建成功 payNo={} orderNo={} channel={}", payNo, request.orderNo(), request.channel());
            return new PrepayResponse(
                    payNo,
                    request.orderNo(),
                    request.channel(),
                    request.amountCent(),
                    PaymentStatus.PAYING,
                    result.paymentParams()
            );
        } catch (RuntimeException exception) {
            String failurePayload = toJson(errorPayload(exception));
            markFailed(payNo, failurePayload);
            paymentOperationLogService.record(
                    payNo,
                    request.orderNo(),
                    request.channel(),
                    PaymentOperationType.PREPAY,
                    PaymentOperationStatus.FAILED,
                    PaymentStatus.FAILED,
                    null,
                    request.amountCent(),
                    requestPayload,
                    failurePayload,
                    exception,
                    startedAtNanos
            );
            log.warn("预支付单创建失败 payNo={} orderNo={} channel={}", payNo, request.orderNo(), request.channel());
            throw exception;
        }
    }

    /**
     * 主动向支付渠道查询支付状态，并在查到已支付时同步本地流水和订单 MQ。
     */
    @Transactional
    public PaymentStatusResponse queryStatus(String payNo, String userUuid) {
        long startedAtNanos = System.nanoTime();
        PaymentRecord record = findByPayNo(payNo);
        assertPaymentUser(record, userUuid);
        String requestPayload = toJson(queryRequestPayload(record));
        log.info("主动查询支付状态 payNo={} orderNo={} channel={} localStatus={}",
                payNo, record.getOrderNo(), record.getChannel(), record.getStatus());
        if (record.getStatus() == PaymentStatus.PAID) {
            paymentOperationLogService.record(
                    payNo,
                    record.getOrderNo(),
                    record.getChannel(),
                    PaymentOperationType.QUERY,
                    PaymentOperationStatus.IGNORED,
                    record.getStatus(),
                    record.getChannelTradeNo(),
                    record.getAmountCent(),
                    requestPayload,
                    toJson(localPaidQueryResponsePayload(record)),
                    null,
                    startedAtNanos
            );
            return toStatusResponse(record);
        }

        PaymentProvider provider = providerRouter.get(record.getChannel());
        PaymentQueryResult result = null;
        try {
            result = provider.queryStatus(record);
            if (result.status() == PaymentStatus.PAID) {
                syncPaidResult(record, result);
                PaymentRecord refreshed = findByPayNo(payNo);
                paymentOperationLogService.record(
                        payNo,
                        refreshed.getOrderNo(),
                        refreshed.getChannel(),
                        PaymentOperationType.QUERY,
                        PaymentOperationStatus.SUCCESS,
                        refreshed.getStatus(),
                        result.channelTradeNo(),
                        result.amountCent(),
                        requestPayload,
                        toJson(queryResponsePayload(result)),
                        null,
                        startedAtNanos
                );
                return toStatusResponse(refreshed);
            }
            paymentOperationLogService.record(
                    payNo,
                    record.getOrderNo(),
                    record.getChannel(),
                    PaymentOperationType.QUERY,
                    PaymentOperationStatus.SUCCESS,
                    result.status(),
                    result.channelTradeNo(),
                    result.amountCent(),
                    requestPayload,
                    toJson(queryResponsePayload(result)),
                    null,
                    startedAtNanos
            );
            return toStatusResponse(record);
        } catch (RuntimeException exception) {
            paymentOperationLogService.record(
                    payNo,
                    record.getOrderNo(),
                    record.getChannel(),
                    PaymentOperationType.QUERY,
                    PaymentOperationStatus.FAILED,
                    result == null ? record.getStatus() : result.status(),
                    result == null ? record.getChannelTradeNo() : result.channelTradeNo(),
                    result == null ? record.getAmountCent() : result.amountCent(),
                    requestPayload,
                    result == null ? toJson(errorPayload(exception)) : toJson(queryResponsePayload(result)),
                    exception,
                    startedAtNanos
            );
            throw exception;
        }
    }

    /**
     * 处理微信或支付宝支付成功回调，并幂等发送订单 MQ。
     */
    @Transactional
    public boolean handlePaidCallback(PaymentCallbackResult result) {
        long startedAtNanos = System.nanoTime();
        PaymentRecord record = null;
        try {
            if (!result.paid()) {
                paymentOperationLogService.record(
                        result.payNo(),
                        null,
                        result.channel(),
                        PaymentOperationType.CALLBACK,
                        PaymentOperationStatus.IGNORED,
                        null,
                        result.channelTradeNo(),
                        result.amountCent(),
                        result.rawPayload(),
                        toJson(callbackResponsePayload(result, "UNPAID")),
                        null,
                        startedAtNanos
                );
                return false;
            }
            record = findByPayNo(result.payNo());
            if (record.getChannel() != result.channel()) {
                throw new BizException("PAY_CHANNEL_NOT_MATCH", "支付回调渠道与支付流水不一致");
            }
            if (!record.getAmountCent().equals(result.amountCent())) {
                throw new BizException("PAY_AMOUNT_NOT_MATCH", "支付回调金额与支付流水不一致");
            }
            if (record.getStatus() == PaymentStatus.PAID) {
                paymentOperationLogService.record(
                        result.payNo(),
                        record.getOrderNo(),
                        result.channel(),
                        PaymentOperationType.CALLBACK,
                        PaymentOperationStatus.IGNORED,
                        record.getStatus(),
                        result.channelTradeNo(),
                        result.amountCent(),
                        result.rawPayload(),
                        toJson(callbackResponsePayload(result, "DUPLICATE_PAID")),
                        null,
                        startedAtNanos
                );
                return false;
            }

            boolean changed = markPaidIfNecessary(
                    result.payNo(),
                    result.channelTradeNo(),
                    result.amountCent(),
                    result.paidAt(),
                    result.rawPayload()
            );
            paymentOperationLogService.record(
                    result.payNo(),
                    record.getOrderNo(),
                    result.channel(),
                    PaymentOperationType.CALLBACK,
                    changed ? PaymentOperationStatus.SUCCESS : PaymentOperationStatus.IGNORED,
                    PaymentStatus.PAID,
                    result.channelTradeNo(),
                    result.amountCent(),
                    result.rawPayload(),
                    toJson(callbackResponsePayload(result, changed ? "PAID_UPDATED" : "NO_CHANGE")),
                    null,
                    startedAtNanos
            );
            if (changed) {
                log.info("支付成功回调已更新流水 payNo={} orderNo={} channel={}",
                        result.payNo(), record.getOrderNo(), result.channel());
                publishAfterCommit(new PaymentNotifyMessage(
                        result.payNo(),
                        record.getOrderNo(),
                        result.channel(),
                        result.channelTradeNo(),
                        result.amountCent(),
                        result.paidAt()
                ));
            }
            return changed;
        } catch (RuntimeException exception) {
            paymentOperationLogService.record(
                    result.payNo(),
                    record == null ? null : record.getOrderNo(),
                    result.channel(),
                    PaymentOperationType.CALLBACK,
                    PaymentOperationStatus.FAILED,
                    record == null ? null : record.getStatus(),
                    result.channelTradeNo(),
                    result.amountCent(),
                    result.rawPayload(),
                    toJson(callbackResponsePayload(result, "FAILED")),
                    exception,
                    startedAtNanos
            );
            throw exception;
        }
    }

    public void recordCallbackParseFailure(
            PaymentChannel channel,
            String payNo,
            String requestPayload,
            RuntimeException exception
    ) {
        paymentOperationLogService.record(
                payNo,
                null,
                channel,
                PaymentOperationType.CALLBACK,
                PaymentOperationStatus.FAILED,
                null,
                null,
                null,
                requestPayload,
                toJson(errorPayload(exception)),
                exception,
                System.nanoTime()
        );
    }

    private void syncPaidResult(PaymentRecord record, PaymentQueryResult result) {
        if (record.getChannel() != result.channel()) {
            throw new BizException("PAY_CHANNEL_NOT_MATCH", "支付查询渠道与支付流水不一致");
        }
        if (!record.getAmountCent().equals(result.amountCent())) {
            throw new BizException("PAY_AMOUNT_NOT_MATCH", "支付查询金额与支付流水不一致");
        }
        boolean changed = markPaidIfNecessary(
                result.payNo(),
                result.channelTradeNo(),
                result.amountCent(),
                result.paidAt(),
                result.rawPayload()
        );
        if (changed) {
            log.info("主动查询确认支付成功 payNo={} orderNo={} channel={}",
                    result.payNo(), record.getOrderNo(), result.channel());
            publishAfterCommit(new PaymentNotifyMessage(
                    result.payNo(),
                    record.getOrderNo(),
                    result.channel(),
                    result.channelTradeNo(),
                    result.amountCent(),
                    result.paidAt()
            ));
        }
    }

    private PaymentRecord findByPayNo(String payNo) {
        PaymentRecord record = paymentRecordMapper.selectOne(new LambdaQueryWrapper<PaymentRecord>()
                .eq(PaymentRecord::getPayNo, payNo)
                .last("LIMIT 1"));
        if (record == null) {
            throw new BizException("PAY_RECORD_NOT_FOUND", "支付流水不存在");
        }
        return record;
    }

    private void markPrepay(String payNo, String channelTradeNo, String channelPrepayId, String paymentParams) {
        paymentRecordMapper.update(null, new LambdaUpdateWrapper<PaymentRecord>()
                .eq(PaymentRecord::getPayNo, payNo)
                .set(PaymentRecord::getStatus, PaymentStatus.PAYING)
                .set(PaymentRecord::getChannelTradeNo, channelTradeNo)
                .set(PaymentRecord::getChannelPrepayId, channelPrepayId)
                .setSql("payment_params = {0}::jsonb", paymentParams)
                .setSql("updated_at = CURRENT_TIMESTAMP")
                .setSql("version = version + 1"));
    }

    private void markFailed(String payNo, String callbackPayload) {
        paymentRecordMapper.update(null, new LambdaUpdateWrapper<PaymentRecord>()
                .eq(PaymentRecord::getPayNo, payNo)
                .set(PaymentRecord::getStatus, PaymentStatus.FAILED)
                .setSql("callback_payload = {0}::jsonb", callbackPayload)
                .setSql("updated_at = CURRENT_TIMESTAMP")
                .setSql("version = version + 1"));
    }

    private boolean markPaidIfNecessary(
            String payNo,
            String channelTradeNo,
            long amountCent,
            OffsetDateTime paidAt,
            String callbackPayload
    ) {
        int rows = paymentRecordMapper.update(null, new LambdaUpdateWrapper<PaymentRecord>()
                .eq(PaymentRecord::getPayNo, payNo)
                .eq(PaymentRecord::getAmountCent, amountCent)
                .ne(PaymentRecord::getStatus, PaymentStatus.PAID)
                .set(PaymentRecord::getStatus, PaymentStatus.PAID)
                .set(PaymentRecord::getChannelTradeNo, channelTradeNo)
                .setSql("callback_payload = {0}::jsonb", callbackPayload)
                .set(PaymentRecord::getPaidAt, paidAt)
                .setSql("updated_at = CURRENT_TIMESTAMP")
                .setSql("version = version + 1"));
        return rows > 0;
    }

    private PaymentStatusResponse toStatusResponse(PaymentRecord record) {
        return new PaymentStatusResponse(
                record.getPayNo(),
                record.getOrderNo(),
                record.getChannel(),
                record.getStatus(),
                record.getAmountCent(),
                record.getChannelTradeNo(),
                record.getPaidAt()
        );
    }

    private void publishAfterCommit(PaymentNotifyMessage message) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            orderPaymentPublisher.publishPaid(message);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                orderPaymentPublisher.publishPaid(message);
            }
        });
    }

    private String nextPayNo() {
        String date = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return "PAY" + date + random;
    }

    private String resolveChannelOpenId(PrepayRequest request) {
        if (StringUtils.hasText(request.channelOpenId())) {
            return request.channelOpenId();
        }
        if (StringUtils.hasText(request.payerId())) {
            return request.payerId();
        }
        throw new BizException("PAY_PAYER_ID_MISSING", "支付渠道用户标识不能为空");
    }

    private void assertPaymentUser(PaymentRecord record, String userUuid) {
        if (!StringUtils.hasText(userUuid) || !userUuid.equals(record.getUserUuid())) {
            throw new BizException("PAY_PAYMENT_USER_NOT_MATCH", "支付流水不属于当前用户");
        }
    }

    private Map<String, Object> prepayRequestPayload(String payNo, PrepayRequest request) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payNo", payNo);
        payload.put("orderNo", request.orderNo());
        payload.put("channel", request.channel());
        payload.put("amountCent", request.amountCent());
        payload.put("subject", request.subject());
        payload.put("description", request.description());
        payload.put("userUuid", request.userUuid());
        payload.put("channelOpenId", request.channelOpenId());
        payload.put("payerId", request.payerId());
        return payload;
    }

    private Map<String, Object> prepayResponsePayload(ChannelPrepayResult result) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("channelTradeNo", result.channelTradeNo());
        payload.put("channelPrepayId", result.channelPrepayId());
        payload.put("paymentParams", result.paymentParams());
        payload.put("rawResponse", result.rawResponse());
        return payload;
    }

    private Map<String, Object> queryRequestPayload(PaymentRecord record) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payNo", record.getPayNo());
        payload.put("orderNo", record.getOrderNo());
        payload.put("channel", record.getChannel());
        payload.put("localStatus", record.getStatus());
        payload.put("channelTradeNo", record.getChannelTradeNo());
        return payload;
    }

    private Map<String, Object> queryResponsePayload(PaymentQueryResult result) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payNo", result.payNo());
        payload.put("channel", result.channel());
        payload.put("paymentStatus", result.status());
        payload.put("channelTradeNo", result.channelTradeNo());
        payload.put("amountCent", result.amountCent());
        payload.put("paidAt", result.paidAt());
        payload.put("rawPayload", result.rawPayload());
        return payload;
    }

    private Map<String, Object> localPaidQueryResponsePayload(PaymentRecord record) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payNo", record.getPayNo());
        payload.put("paymentStatus", record.getStatus());
        payload.put("channelTradeNo", record.getChannelTradeNo());
        payload.put("skippedChannelQuery", true);
        return payload;
    }

    private Map<String, Object> callbackResponsePayload(PaymentCallbackResult result, String action) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payNo", result.payNo());
        payload.put("channel", result.channel());
        payload.put("channelTradeNo", result.channelTradeNo());
        payload.put("amountCent", result.amountCent());
        payload.put("paid", result.paid());
        payload.put("paidAt", result.paidAt());
        payload.put("action", action);
        return payload;
    }

    private Map<String, Object> errorPayload(RuntimeException exception) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("errorType", exception.getClass().getName());
        payload.put("message", exception.getMessage());
        if (exception instanceof BizException bizException) {
            payload.put("code", bizException.code());
        }
        return payload;
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new BizException("PAY_JSON_FAILED", "支付报文序列化失败");
        }
    }
}
