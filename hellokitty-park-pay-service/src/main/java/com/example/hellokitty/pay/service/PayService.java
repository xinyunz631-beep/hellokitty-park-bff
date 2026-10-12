package com.example.hellokitty.pay.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.hellokitty.common.api.ModuleStatus;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.pay.config.PayProperties;
import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentOperationStatus;
import com.example.hellokitty.pay.domain.PaymentOperationType;
import com.example.hellokitty.pay.domain.PaymentRefundRecord;
import com.example.hellokitty.pay.domain.PaymentRecord;
import com.example.hellokitty.pay.domain.PaymentStatus;
import com.example.hellokitty.pay.dto.PaymentCallbackResult;
import com.example.hellokitty.pay.dto.PaymentNotifyMessage;
import com.example.hellokitty.pay.dto.PaymentQueryResult;
import com.example.hellokitty.pay.dto.PaymentStatusResponse;
import com.example.hellokitty.pay.dto.PrepayRequest;
import com.example.hellokitty.pay.dto.PrepayResponse;
import com.example.hellokitty.pay.dto.RefundRequest;
import com.example.hellokitty.pay.dto.RefundResponse;
import com.example.hellokitty.pay.mapper.PaymentRefundMapper;
import com.example.hellokitty.pay.mapper.PaymentRecordMapper;
import com.example.hellokitty.pay.mq.OrderPaymentPublisher;
import com.example.hellokitty.pay.provider.ChannelPrepayResult;
import com.example.hellokitty.pay.provider.ChannelRefundResult;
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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 支付业务入口，由 BFF 通过内部 HTTP 调用。
 */
@Service
public class PayService {

    private static final Logger log = LoggerFactory.getLogger(PayService.class);

    private static final TypeReference<Map<String, Object>> OBJECT_MAP_TYPE = new TypeReference<>() {
    };

    private final PaymentRecordMapper paymentRecordMapper;

    private final PaymentRefundMapper paymentRefundMapper;

    private final PaymentProviderRouter providerRouter;

    private final OrderPaymentPublisher orderPaymentPublisher;

    private final PaymentOperationLogService paymentOperationLogService;

    private final PayProperties payProperties;

    private final ObjectMapper objectMapper;

    public PayService(
            PaymentRecordMapper paymentRecordMapper,
            PaymentRefundMapper paymentRefundMapper,
            PaymentProviderRouter providerRouter,
            OrderPaymentPublisher orderPaymentPublisher,
            PaymentOperationLogService paymentOperationLogService,
            PayProperties payProperties,
            ObjectMapper objectMapper
    ) {
        this.paymentRecordMapper = paymentRecordMapper;
        this.paymentRefundMapper = paymentRefundMapper;
        this.providerRouter = providerRouter;
        this.orderPaymentPublisher = orderPaymentPublisher;
        this.paymentOperationLogService = paymentOperationLogService;
        this.payProperties = payProperties;
        this.objectMapper = objectMapper;
    }

    /**
     * 记录支付退款流水，并按配置调用真实支付渠道或 mock 渠道退款。
     */
    @Transactional
    public RefundResponse refund(RefundRequest request) {
        long startedAtNanos = System.nanoTime();
        PaymentRefundRecord existed = findRefundByRefundNo(request.refundNo());
        if (existed != null) {
            paymentOperationLogService.record(
                    existed.getPayNo(),
                    existed.getOrderNo(),
                    existed.getChannel(),
                    PaymentOperationType.REFUND,
                    PaymentOperationStatus.IGNORED,
                    PaymentStatus.PAID,
                    null,
                    existed.getAmountCent(),
                    toJson(refundRequestPayload(request)),
                    toJson(refundResponsePayload(existed, true)),
                    null,
                    startedAtNanos
            );
            return toRefundResponse(existed, true);
        }

        PaymentRecord payment = findByPayNo(request.payNo());
        attachSceneType(payment);
        if (!payment.getOrderNo().equals(request.orderNo())) {
            throw new BizException("PAY_REFUND_ORDER_NOT_MATCH", "退款订单号与支付流水不一致");
        }
        if (payment.getStatus() != PaymentStatus.PAID) {
            throw new BizException("PAY_REFUND_STATUS_INVALID", "只有已支付流水允许退款");
        }
        List<PaymentRefundRecord> successfulRefunds = paymentRefundMapper.selectList(new LambdaQueryWrapper<PaymentRefundRecord>()
                        .eq(PaymentRefundRecord::getPayNo, request.payNo())
                        .eq(PaymentRefundRecord::getRefundStatus, "SUCCESS"));
        long refundedAmount = successfulRefunds.stream()
                .mapToLong(PaymentRefundRecord::getAmountCent)
                .sum();
        if (request.amountCent() <= 0) {
            throw new BizException("PAY_REFUND_AMOUNT_INVALID", "退款金额超过可退金额");
        }
        if (refundedAmount + request.amountCent() > payment.getAmountCent()) {
            PaymentRefundRecord reusableRefund = reusableSuccessfulRefund(successfulRefunds, request);
            if (reusableRefund != null) {
                paymentOperationLogService.record(
                        reusableRefund.getPayNo(),
                        reusableRefund.getOrderNo(),
                        reusableRefund.getChannel(),
                        PaymentOperationType.REFUND,
                        PaymentOperationStatus.IGNORED,
                        PaymentStatus.PAID,
                        reusableRefund.getPayRefundNo(),
                        reusableRefund.getAmountCent(),
                        toJson(refundRequestPayload(request)),
                        toJson(refundResponsePayload(reusableRefund, true)),
                        null,
                        startedAtNanos
                );
                return toRefundResponse(reusableRefund, true);
            }
            throw new BizException("PAY_REFUND_AMOUNT_INVALID", "退款金额超过可退金额");
        }

        PaymentRefundRecord refund = new PaymentRefundRecord();
        refund.setPayRefundNo(nextRefundNo());
        refund.setRefundNo(request.refundNo());
        refund.setPayNo(payment.getPayNo());
        refund.setOrderNo(payment.getOrderNo());
        refund.setChannel(payment.getChannel());
        refund.setAmountCent(request.amountCent());
        refund.setCurrency(payment.getCurrency());
        refund.setRefundStatus("PROCESSING");
        refund.setReason(request.reason());
        refund.setRequestPayload(toJson(refundRequestPayload(request)));
        paymentRefundMapper.insert(refund);

        PaymentProvider provider = providerRouter.get(payment.getChannel());
        ChannelRefundResult channelRefund = provider.refund(payment, request);
        String refundStatus = normalizeRefundStatus(channelRefund.refundStatus());
        refund.setRefundStatus(refundStatus);
        Map<String, Object> responsePayload = refundResponsePayload(refund, false, channelRefund);
        paymentRefundMapper.update(null, new LambdaUpdateWrapper<PaymentRefundRecord>()
                .eq(PaymentRefundRecord::getPayRefundNo, refund.getPayRefundNo())
                .set(PaymentRefundRecord::getRefundStatus, refundStatus)
                .setSql("response_payload = {0}::jsonb", toJson(responsePayload))
                .set(PaymentRefundRecord::getRefundedAt,
                        refundSucceeded(refundStatus) ? firstTime(channelRefund.refundedAt(), OffsetDateTime.now()) : null)
                .setSql("updated_at = CURRENT_TIMESTAMP")
                .setSql("version = version + 1"));
        PaymentRefundRecord refreshed = findRefundByRefundNo(request.refundNo());
        paymentOperationLogService.record(
                payment.getPayNo(),
                payment.getOrderNo(),
                payment.getChannel(),
                PaymentOperationType.REFUND,
                PaymentOperationStatus.SUCCESS,
                PaymentStatus.PAID,
                firstText(channelRefund.channelRefundNo(), payment.getChannelTradeNo()),
                request.amountCent(),
                toJson(refundRequestPayload(request)),
                toJson(refundResponsePayload(refreshed, false, channelRefund)),
                null,
                startedAtNanos
        );
        log.info("支付退款已处理 payRefundNo={} refundNo={} payNo={} amountCent={}",
                refreshed.getPayRefundNo(), refreshed.getRefundNo(), refreshed.getPayNo(), refreshed.getAmountCent());
        return new RefundResponse(
                refreshed.getPayRefundNo(),
                refreshed.getRefundNo(),
                refreshed.getOrderNo(),
                refreshed.getPayNo(),
                refreshed.getChannel(),
                refreshed.getAmountCent(),
                refreshed.getRefundStatus(),
                refreshed.getRefundedAt(),
                refundResponsePayload(refreshed, false, channelRefund)
        );
    }

    private PaymentRefundRecord reusableSuccessfulRefund(
            List<PaymentRefundRecord> successfulRefunds,
            RefundRequest request
    ) {
        return successfulRefunds.stream()
                .filter(refund -> request.orderNo().equals(refund.getOrderNo()))
                .filter(refund -> request.payNo().equals(refund.getPayNo()))
                .filter(refund -> Long.valueOf(request.amountCent()).equals(refund.getAmountCent()))
                .findFirst()
                .orElse(null);
    }

    /**
     * 主动查询渠道退款状态，并同步本地退款流水。
     */
    @Transactional
    public RefundResponse queryRefund(String refundNo) {
        long startedAtNanos = System.nanoTime();
        PaymentRefundRecord refund = findRefundByRefundNo(refundNo);
        if (refund == null) {
            throw new BizException("PAY_REFUND_NOT_FOUND", "支付退款流水不存在");
        }
        if (refundTerminal(refund.getRefundStatus())) {
            paymentOperationLogService.record(
                    refund.getPayNo(),
                    refund.getOrderNo(),
                    refund.getChannel(),
                    PaymentOperationType.REFUND,
                    PaymentOperationStatus.IGNORED,
                    PaymentStatus.PAID,
                    refund.getPayRefundNo(),
                    refund.getAmountCent(),
                    null,
                    toJson(refundResponsePayload(refund, true)),
                    null,
                    startedAtNanos
            );
            return toRefundResponse(refund, true);
        }

        PaymentRecord payment = findByPayNo(refund.getPayNo());
        attachSceneType(payment);
        ChannelRefundResult channelRefund = null;
        try {
            channelRefund = providerRouter.get(refund.getChannel()).queryRefund(payment, refund.getRefundNo());
            String refundStatus = normalizeRefundStatus(channelRefund.refundStatus());
            refund.setRefundStatus(refundStatus);
            Map<String, Object> responsePayload = refundResponsePayload(refund, false, channelRefund);
            paymentRefundMapper.update(null, new LambdaUpdateWrapper<PaymentRefundRecord>()
                    .eq(PaymentRefundRecord::getPayRefundNo, refund.getPayRefundNo())
                    .set(PaymentRefundRecord::getRefundStatus, refundStatus)
                    .setSql("response_payload = {0}::jsonb", toJson(responsePayload))
                    .set(PaymentRefundRecord::getRefundedAt,
                            refundSucceeded(refundStatus) ? firstTime(channelRefund.refundedAt(), OffsetDateTime.now()) : null)
                    .setSql("updated_at = CURRENT_TIMESTAMP")
                    .setSql("version = version + 1"));
            PaymentRefundRecord refreshed = findRefundByRefundNo(refundNo);
            paymentOperationLogService.record(
                    refreshed.getPayNo(),
                    refreshed.getOrderNo(),
                    refreshed.getChannel(),
                    PaymentOperationType.REFUND,
                    PaymentOperationStatus.SUCCESS,
                    PaymentStatus.PAID,
                    firstText(channelRefund.channelRefundNo(), refreshed.getPayRefundNo()),
                    refreshed.getAmountCent(),
                    null,
                    toJson(refundResponsePayload(refreshed, false, channelRefund)),
                    null,
                    startedAtNanos
            );
            return new RefundResponse(
                    refreshed.getPayRefundNo(),
                    refreshed.getRefundNo(),
                    refreshed.getOrderNo(),
                    refreshed.getPayNo(),
                    refreshed.getChannel(),
                    refreshed.getAmountCent(),
                    refreshed.getRefundStatus(),
                    refreshed.getRefundedAt(),
                    refundResponsePayload(refreshed, false, channelRefund)
            );
        } catch (RuntimeException exception) {
            paymentOperationLogService.record(
                    refund.getPayNo(),
                    refund.getOrderNo(),
                    refund.getChannel(),
                    PaymentOperationType.REFUND,
                    PaymentOperationStatus.FAILED,
                    PaymentStatus.PAID,
                    channelRefund == null ? refund.getPayRefundNo() : channelRefund.channelRefundNo(),
                    refund.getAmountCent(),
                    null,
                    channelRefund == null ? toJson(errorPayload(exception)) : toJson(refundResponsePayload(refund, false, channelRefund)),
                    exception,
                    startedAtNanos
            );
            throw exception;
        }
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
        String sceneType = resolveSceneType(request.sceneType(), request.orderNo(), null);
        PaymentRecord reusableRecord = findReusablePrepayRecord(request);
        if (reusableRecord != null) {
            attachSceneType(reusableRecord);
            paymentOperationLogService.record(
                    reusableRecord.getPayNo(),
                    request.orderNo(),
                    request.channel(),
                    PaymentOperationType.PREPAY,
                    PaymentOperationStatus.IGNORED,
                    reusableRecord.getStatus(),
                    reusableRecord.getChannelTradeNo(),
                    request.amountCent(),
                    toJson(prepayRequestPayload(reusableRecord.getPayNo(), request, sceneType)),
                    toJson(prepayResponsePayload(reusableRecord)),
                    null,
                    startedAtNanos
            );
            log.info(
                    "复用预支付单 payNo={} orderNo={} channel={} status={}",
                    reusableRecord.getPayNo(),
                    request.orderNo(),
                    request.channel(),
                    reusableRecord.getStatus()
            );
            return new PrepayResponse(
                    reusableRecord.getPayNo(),
                    request.orderNo(),
                    request.channel(),
                    reusableRecord.getAmountCent(),
                    reusableRecord.getStatus(),
                    paymentParams(reusableRecord)
            );
        }

        String payNo = nextPayNo();
        String requestPayload = toJson(prepayRequestPayload(payNo, request, sceneType));
        log.info(
                "创建预支付单 payNo={} orderNo={} sceneType={} channel={} amountCent={}",
                payNo,
                request.orderNo(),
                sceneType,
                request.channel(),
                request.amountCent()
        );
        PaymentRecord record = new PaymentRecord();
        record.setPayNo(payNo);
        record.setOrderNo(request.orderNo());
        record.setSceneType(sceneType);
        record.setChannel(request.channel());
        record.setSubject(request.subject());
        record.setDescription(request.description());
        record.setAmountCent(request.amountCent());
        record.setCurrency("CNY");
        record.setAppId(resolvePaymentAppId(request, sceneType));
        record.setUserUuid(request.userUuid());
        record.setChannelOpenId(resolveChannelOpenId(request));
        record.setPayerId(resolveChannelOpenId(request));
        record.setStatus(PaymentStatus.INIT);
        record.setRequestPayload(requestPayload);
        paymentRecordMapper.insert(record);

        PaymentProvider provider = providerRouter.get(request.channel());
        try {
            ChannelPrepayResult result = provider.prepay(record, request);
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
        attachSceneType(record);
        assertPaymentUser(record, userUuid);
        String requestPayload = toJson(queryRequestPayload(record));
        log.info("主动查询支付状态 payNo={} orderNo={} sceneType={} channel={} localStatus={}",
                payNo, record.getOrderNo(), record.getSceneType(), record.getChannel(), record.getStatus());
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
            attachSceneType(record);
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

    private void attachSceneType(PaymentRecord record) {
        record.setSceneType(resolveSceneType(record.getSceneType(), record.getOrderNo(), record.getRequestPayload()));
    }

    private PaymentRefundRecord findRefundByRefundNo(String refundNo) {
        if (!StringUtils.hasText(refundNo)) {
            return null;
        }
        return paymentRefundMapper.selectOne(new LambdaQueryWrapper<PaymentRefundRecord>()
                .eq(PaymentRefundRecord::getRefundNo, refundNo)
                .last("LIMIT 1"));
    }

    private PaymentRecord findReusablePrepayRecord(PrepayRequest request) {
        PaymentRecord record = paymentRecordMapper.selectOne(new LambdaQueryWrapper<PaymentRecord>()
                .eq(PaymentRecord::getOrderNo, request.orderNo())
                .eq(PaymentRecord::getAmountCent, request.amountCent())
                .eq(PaymentRecord::getChannel, request.channel())
                .eq(StringUtils.hasText(request.userUuid()), PaymentRecord::getUserUuid, request.userUuid())
                .in(PaymentRecord::getStatus, PaymentStatus.PAYING, PaymentStatus.PAID)
                .orderByDesc(PaymentRecord::getId)
                .last("LIMIT 1"));
        if (record == null) {
            return null;
        }
        if (record.getStatus() == PaymentStatus.PAID) {
            return record;
        }
        if (StringUtils.hasText(record.getChannelPrepayId()) && StringUtils.hasText(record.getPaymentParams())) {
            return record;
        }
        return null;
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

    private String nextRefundNo() {
        String date = OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String random = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        return "PFR" + date + random;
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

    private String resolvePaymentAppId(PrepayRequest request, String sceneType) {
        if (request.channel() == PaymentChannel.WECHAT) {
            return payProperties.resolveWechat(sceneType).getAppId();
        }
        return request.appId();
    }

    private void assertPaymentUser(PaymentRecord record, String userUuid) {
        if (!StringUtils.hasText(userUuid) || !userUuid.equals(record.getUserUuid())) {
            throw new BizException("PAY_PAYMENT_USER_NOT_MATCH", "支付流水不属于当前用户");
        }
    }

    private Map<String, Object> prepayRequestPayload(String payNo, PrepayRequest request, String sceneType) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payNo", payNo);
        payload.put("orderNo", request.orderNo());
        payload.put("sceneType", sceneType);
        payload.put("channel", request.channel());
        payload.put("amountCent", request.amountCent());
        payload.put("subject", request.subject());
        payload.put("description", request.description());
        payload.put("attach", request.attach());
        payload.put("appId", request.appId());
        payload.put("userUuid", request.userUuid());
        payload.put("channelOpenId", request.channelOpenId());
        payload.put("payerId", request.payerId());
        payload.put("goodsDetails", request.goodsDetails());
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

    private Map<String, Object> prepayResponsePayload(PaymentRecord record) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payNo", record.getPayNo());
        payload.put("channelTradeNo", record.getChannelTradeNo());
        payload.put("channelPrepayId", record.getChannelPrepayId());
        payload.put("status", record.getStatus());
        payload.put("paymentParams", paymentParams(record));
        return payload;
    }

    private Map<String, Object> paymentParams(PaymentRecord record) {
        if (record == null || !StringUtils.hasText(record.getPaymentParams())) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(record.getPaymentParams(), OBJECT_MAP_TYPE);
        } catch (JacksonException exception) {
            log.warn("支付参数解析失败 payNo={}", record.getPayNo(), exception);
            return Map.of();
        }
    }

    private Map<String, Object> queryRequestPayload(PaymentRecord record) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payNo", record.getPayNo());
        payload.put("orderNo", record.getOrderNo());
        payload.put("sceneType", record.getSceneType());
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

    private Map<String, Object> refundRequestPayload(RefundRequest request) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("refundNo", request.refundNo());
        payload.put("orderNo", request.orderNo());
        payload.put("payNo", request.payNo());
        payload.put("amountCent", request.amountCent());
        payload.put("reason", request.reason());
        return payload;
    }

    private Map<String, Object> refundResponsePayload(PaymentRefundRecord record, boolean duplicated) {
        return refundResponsePayload(record, duplicated, null);
    }

    private Map<String, Object> refundResponsePayload(
            PaymentRefundRecord record,
            boolean duplicated,
            ChannelRefundResult channelRefund
    ) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("payRefundNo", record.getPayRefundNo());
        payload.put("refundNo", record.getRefundNo());
        payload.put("orderNo", record.getOrderNo());
        payload.put("payNo", record.getPayNo());
        payload.put("channel", record.getChannel());
        payload.put("amountCent", record.getAmountCent());
        payload.put("refundStatus", record.getRefundStatus());
        payload.put("mockLocalRefund", channelRefund != null && channelRefund.mock());
        if (channelRefund != null) {
            payload.put("channelRefundNo", channelRefund.channelRefundNo());
            payload.put("channelRefundStatus", channelRefund.refundStatus());
            payload.put("channelPayload", channelRefund.rawPayload());
        }
        payload.put("duplicated", duplicated);
        return payload;
    }

    private RefundResponse toRefundResponse(PaymentRefundRecord record, boolean duplicated) {
        return new RefundResponse(
                record.getPayRefundNo(),
                record.getRefundNo(),
                record.getOrderNo(),
                record.getPayNo(),
                record.getChannel(),
                record.getAmountCent(),
                record.getRefundStatus(),
                record.getRefundedAt(),
                refundResponsePayload(record, duplicated)
        );
    }

    private String normalizeRefundStatus(String refundStatus) {
        if (!StringUtils.hasText(refundStatus)) {
            return "PROCESSING";
        }
        return refundStatus.trim().toUpperCase(Locale.ROOT);
    }

    private boolean refundSucceeded(String refundStatus) {
        return "SUCCESS".equalsIgnoreCase(refundStatus) || "SUCCEEDED".equalsIgnoreCase(refundStatus);
    }

    private boolean refundTerminal(String refundStatus) {
        String normalized = normalizeRefundStatus(refundStatus);
        return refundSucceeded(normalized) || List.of("FAILED", "REJECTED", "CLOSED", "ABNORMAL").contains(normalized);
    }

    private OffsetDateTime firstTime(OffsetDateTime candidate, OffsetDateTime fallback) {
        return candidate == null ? fallback : candidate;
    }

    private String firstText(String candidate, String fallback) {
        return StringUtils.hasText(candidate) ? candidate : fallback;
    }

    private String resolveSceneType(String explicitSceneType, String orderNo, String requestPayload) {
        if (StringUtils.hasText(explicitSceneType)) {
            return explicitSceneType.trim().toUpperCase(Locale.ROOT);
        }
        String sceneType = sceneTypeFromOrderNo(orderNo);
        if (StringUtils.hasText(sceneType)) {
            return sceneType;
        }
        return sceneTypeFromPayload(requestPayload);
    }

    private String sceneTypeFromOrderNo(String orderNo) {
        if (!StringUtils.hasText(orderNo)) {
            return "";
        }
        String normalized = orderNo.trim().toUpperCase(Locale.ROOT);
        if (normalized.startsWith("TKT")) {
            return "TICKET";
        }
        if (normalized.startsWith("MAL")) {
            return "MALL";
        }
        if (normalized.startsWith("HTL")) {
            return "HOTEL";
        }
        return "";
    }

    private String sceneTypeFromPayload(String requestPayload) {
        if (!StringUtils.hasText(requestPayload)) {
            return "";
        }
        try {
            JsonNode root = objectMapper.readTree(requestPayload);
            String sceneType = root.path("sceneType").asText("");
            return StringUtils.hasText(sceneType) ? sceneType.trim().toUpperCase(Locale.ROOT) : "";
        } catch (JacksonException exception) {
            return "";
        }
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
