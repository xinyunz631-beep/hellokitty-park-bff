package com.example.hellokitty.pay.provider;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.pay.config.PayProperties;
import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentRecord;
import com.example.hellokitty.pay.domain.PaymentStatus;
import com.example.hellokitty.pay.dto.PaymentCallbackResult;
import com.example.hellokitty.pay.dto.PaymentQueryResult;
import com.example.hellokitty.pay.dto.PrepayGoodsDetail;
import com.example.hellokitty.pay.dto.PrepayRequest;
import com.example.hellokitty.pay.dto.RefundRequest;
import com.wechat.pay.java.core.Config;
import com.wechat.pay.java.core.RSAAutoCertificateConfig;
import com.wechat.pay.java.core.RSAPublicKeyConfig;
import com.wechat.pay.java.core.notification.AutoCertificateNotificationConfig;
import com.wechat.pay.java.core.notification.NotificationConfig;
import com.wechat.pay.java.core.notification.NotificationParser;
import com.wechat.pay.java.core.notification.RSAPublicKeyNotificationConfig;
import com.wechat.pay.java.core.notification.RequestParam;
import com.wechat.pay.java.service.payments.jsapi.JsapiServiceExtension;
import com.wechat.pay.java.service.payments.jsapi.model.Amount;
import com.wechat.pay.java.service.payments.jsapi.model.Detail;
import com.wechat.pay.java.service.payments.jsapi.model.GoodsDetail;
import com.wechat.pay.java.service.payments.jsapi.model.Payer;
import com.wechat.pay.java.service.payments.jsapi.model.PrepayWithRequestPaymentResponse;
import com.wechat.pay.java.service.payments.jsapi.model.QueryOrderByOutTradeNoRequest;
import com.wechat.pay.java.service.payments.model.Transaction;
import com.wechat.pay.java.service.refund.RefundService;
import com.wechat.pay.java.service.refund.model.AmountReq;
import com.wechat.pay.java.service.refund.model.CreateRequest;
import com.wechat.pay.java.service.refund.model.QueryByOutRefundNoRequest;
import com.wechat.pay.java.service.refund.model.Refund;
import com.wechat.pay.java.service.refund.model.Status;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 微信支付 JSAPI/小程序支付适配器。
 */
@Component
public class WechatPaymentProvider implements PaymentProvider {

    private static final Logger log = LoggerFactory.getLogger(WechatPaymentProvider.class);

    private final PayProperties properties;

    private final ObjectMapper objectMapper;

    public WechatPaymentProvider(PayProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public PaymentChannel channel() {
        return PaymentChannel.WECHAT;
    }

    @Override
    public ChannelPrepayResult prepay(PaymentRecord record) {
        return prepay(record, null);
    }

    @Override
    public ChannelPrepayResult prepay(PaymentRecord record, PrepayRequest prepayRequest) {
        PayProperties.Wechat wechat = properties.resolveWechat(record.getSceneType());
        String appId = wechat.getAppId();
        assertConfigured(wechat, record.getSceneType(), appId);
        log.info("wechat.prepay sceneType={} mchId={} appId={} configMode={}",
                record.getSceneType(), wechat.getMchId(), appId, configMode(wechat));
        JsapiServiceExtension service = new JsapiServiceExtension.Builder()
                .config(wechatConfig(wechat))
                .build();

        com.wechat.pay.java.service.payments.jsapi.model.PrepayRequest request =
                buildWechatPrepayRequest(record, prepayRequest, wechat, appId);

        PrepayWithRequestPaymentResponse response = service.prepayWithRequestPayment(request);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("appId", response.getAppId());
        params.put("timeStamp", response.getTimeStamp());
        params.put("nonceStr", response.getNonceStr());
        params.put("package", response.getPackageVal());
        params.put("signType", response.getSignType());
        params.put("paySign", response.getPaySign());

        return new ChannelPrepayResult(
                "",
                extractPrepayId(response.getPackageVal()),
                params,
                toJson(params)
        );
    }

    com.wechat.pay.java.service.payments.jsapi.model.PrepayRequest buildWechatPrepayRequest(
            PaymentRecord record,
            PrepayRequest prepayRequest,
            PayProperties.Wechat wechat,
            String appId
    ) {
        com.wechat.pay.java.service.payments.jsapi.model.PrepayRequest request =
                new com.wechat.pay.java.service.payments.jsapi.model.PrepayRequest();
        request.setAppid(appId);
        request.setMchid(wechat.getMchId());
        request.setDescription(record.getSubject());
        request.setOutTradeNo(record.getPayNo());
        request.setNotifyUrl(wechat.getNotifyUrl());
        if (prepayRequest != null && StringUtils.hasText(prepayRequest.attach())) {
            request.setAttach(prepayRequest.attach());
        }

        Amount amount = new Amount();
        amount.setTotal(Math.toIntExact(record.getAmountCent()));
        amount.setCurrency(record.getCurrency());
        request.setAmount(amount);

        Payer payer = new Payer();
        payer.setOpenid(payerIdentity(record));
        request.setPayer(payer);
        Detail detail = "TICKET".equalsIgnoreCase(record.getSceneType())
                ? toWechatDetail(prepayRequest == null ? null : prepayRequest.goodsDetails())
                : null;
        if (detail != null) {
            request.setDetail(detail);
        }
        return request;
    }

    static Detail toWechatDetail(List<PrepayGoodsDetail> goodsDetails) {
        if (goodsDetails == null || goodsDetails.isEmpty()) {
            return null;
        }
        List<GoodsDetail> details = goodsDetails.stream()
                .map(item -> {
                    GoodsDetail goodsDetail = new GoodsDetail();
                    goodsDetail.setMerchantGoodsId(item.merchantGoodsId());
                    goodsDetail.setGoodsName(item.goodsName());
                    goodsDetail.setQuantity(item.quantity());
                    goodsDetail.setUnitPrice(Math.toIntExact(item.unitPriceCent()));
                    return goodsDetail;
                })
                .toList();
        Detail detail = new Detail();
        detail.setGoodsDetail(details);
        return detail;
    }

    @Override
    public ChannelRefundResult refund(PaymentRecord record, RefundRequest request) {
        PayProperties.Wechat wechat = properties.resolveWechat(record.getSceneType());
        assertConfigured(wechat, record.getSceneType(), wechat.getAppId());
        log.info("wechat.refund sceneType={} mchId={} payNo={} refundNo={} configMode={}",
                record.getSceneType(), wechat.getMchId(), record.getPayNo(), request.refundNo(), configMode(wechat));

        CreateRequest createRequest = new CreateRequest();
        if (StringUtils.hasText(record.getChannelTradeNo())) {
            createRequest.setTransactionId(record.getChannelTradeNo());
        } else {
            createRequest.setOutTradeNo(record.getPayNo());
        }
        createRequest.setOutRefundNo(request.refundNo());
        createRequest.setReason(request.reason());

        AmountReq amount = new AmountReq();
        amount.setRefund(request.amountCent());
        amount.setTotal(record.getAmountCent());
        amount.setCurrency(record.getCurrency());
        createRequest.setAmount(amount);

        Refund response = new RefundService.Builder()
                .config(wechatConfig(wechat))
                .build()
                .create(createRequest);
        return new ChannelRefundResult(
                response.getRefundId(),
                response.getOutRefundNo(),
                refundStatus(response.getStatus()),
                parseWechatTime(response.getSuccessTime()),
                refundPayload(response),
                false
        );
    }

    @Override
    public ChannelRefundResult queryRefund(PaymentRecord record, String refundNo) {
        PayProperties.Wechat wechat = properties.resolveWechat(record.getSceneType());
        assertConfigured(wechat, record.getSceneType(), wechat.getAppId());
        log.info("wechat.refund.query sceneType={} mchId={} payNo={} refundNo={} configMode={}",
                record.getSceneType(), wechat.getMchId(), record.getPayNo(), refundNo, configMode(wechat));

        QueryByOutRefundNoRequest queryRequest = new QueryByOutRefundNoRequest();
        queryRequest.setOutRefundNo(refundNo);
        Refund response = new RefundService.Builder()
                .config(wechatConfig(wechat))
                .build()
                .queryByOutRefundNo(queryRequest);
        return new ChannelRefundResult(
                response.getRefundId(),
                response.getOutRefundNo(),
                refundStatus(response.getStatus()),
                parseWechatTime(response.getSuccessTime()),
                refundPayload(response),
                false
        );
    }

    @Override
    public PaymentCallbackResult parseCallback(
            HttpServletRequest request,
            String rawBody,
            Map<String, String> formParams
    ) {
        RuntimeException lastException = null;
        for (PayProperties.Wechat wechat : properties.wechatCandidates()) {
            if (!isConfigured(wechat, wechat.getAppId())) {
                continue;
            }
            try {
                return parseCallbackWith(wechat, request, rawBody);
            } catch (RuntimeException exception) {
                lastException = exception;
            }
        }
        if (lastException != null) {
            throw lastException;
        }
        throw new BizException("WECHAT_PAY_CONFIG_MISSING", "微信支付配置不完整");
    }

    @Override
    public PaymentQueryResult queryStatus(PaymentRecord record) {
        PayProperties.Wechat wechat = properties.resolveWechat(record.getSceneType());
        assertConfigured(wechat, record.getSceneType(), wechat.getAppId());

        QueryOrderByOutTradeNoRequest request = new QueryOrderByOutTradeNoRequest();
        request.setMchid(wechat.getMchId());
        request.setOutTradeNo(record.getPayNo());
        Transaction transaction = new JsapiServiceExtension.Builder()
                .config(wechatConfig(wechat))
                .build()
                .queryOrderByOutTradeNo(request);

        PaymentStatus status = transaction.getTradeState() == Transaction.TradeStateEnum.SUCCESS
                ? PaymentStatus.PAID
                : record.getStatus();
        long amountCent = transaction.getAmount() == null || transaction.getAmount().getTotal() == null
                ? record.getAmountCent()
                : transaction.getAmount().getTotal();
        return new PaymentQueryResult(
                PaymentChannel.WECHAT,
                transaction.getOutTradeNo(),
                transaction.getTransactionId(),
                amountCent,
                status,
                parseWechatTime(transaction.getSuccessTime()),
                transaction.toString()
        );
    }

    private PaymentCallbackResult parseCallbackWith(
            PayProperties.Wechat wechat,
            HttpServletRequest request,
            String rawBody
    ) {
        RequestParam requestParam = new RequestParam.Builder()
                .serialNumber(request.getHeader("Wechatpay-Serial"))
                .nonce(request.getHeader("Wechatpay-Nonce"))
                .signature(request.getHeader("Wechatpay-Signature"))
                .timestamp(request.getHeader("Wechatpay-Timestamp"))
                .signType(request.getHeader("Wechatpay-Signature-Type"))
                .body(rawBody)
                .build();

        NotificationParser parser = new NotificationParser(notificationConfig(wechat));
        Transaction transaction = parser.parse(requestParam, Transaction.class);
        boolean paid = transaction.getTradeState() == Transaction.TradeStateEnum.SUCCESS;
        long amountCent = transaction.getAmount() == null || transaction.getAmount().getTotal() == null
                ? 0L
                : transaction.getAmount().getTotal();

        return new PaymentCallbackResult(
                PaymentChannel.WECHAT,
                transaction.getOutTradeNo(),
                transaction.getTransactionId(),
                amountCent,
                paid,
                parseWechatTime(transaction.getSuccessTime()),
                rawBody
        );
    }

    Config wechatConfig(PayProperties.Wechat wechat) {
        if (usesPublicKeyMode(wechat)) {
            RSAPublicKeyConfig.Builder builder = new RSAPublicKeyConfig.Builder()
                    .merchantId(wechat.getMchId())
                    .merchantSerialNumber(wechat.getMerchantSerialNumber())
                    .apiV3Key(wechat.getApiV3Key())
                    .publicKeyId(wechat.getPublicKeyId());
            if (StringUtils.hasText(wechat.getPrivateKeyPath())) {
                builder.privateKeyFromPath(wechat.getPrivateKeyPath());
            } else {
                builder.privateKey(wechat.getPrivateKey());
            }
            if (StringUtils.hasText(wechat.getPublicKeyPath())) {
                builder.publicKeyFromPath(wechat.getPublicKeyPath());
            } else {
                builder.publicKey(wechat.getPublicKey());
            }
            return builder.build();
        }
        RSAAutoCertificateConfig.Builder builder = new RSAAutoCertificateConfig.Builder()
                .merchantId(wechat.getMchId())
                .merchantSerialNumber(wechat.getMerchantSerialNumber())
                .apiV3Key(wechat.getApiV3Key());
        if (StringUtils.hasText(wechat.getPrivateKeyPath())) {
            builder.privateKeyFromPath(wechat.getPrivateKeyPath());
        } else {
            builder.privateKey(wechat.getPrivateKey());
        }
        return builder.build();
    }

    NotificationConfig notificationConfig(PayProperties.Wechat wechat) {
        if (usesPublicKeyMode(wechat)) {
            RSAPublicKeyNotificationConfig.Builder builder = new RSAPublicKeyNotificationConfig.Builder()
                    .publicKeyId(wechat.getPublicKeyId())
                    .apiV3Key(wechat.getApiV3Key());
            if (StringUtils.hasText(wechat.getPublicKeyPath())) {
                builder.publicKeyFromPath(wechat.getPublicKeyPath());
            } else {
                builder.publicKey(wechat.getPublicKey());
            }
            return builder.build();
        }
        AutoCertificateNotificationConfig.Builder builder = new AutoCertificateNotificationConfig.Builder()
                .merchantId(wechat.getMchId())
                .merchantSerialNumber(wechat.getMerchantSerialNumber())
                .apiV3Key(wechat.getApiV3Key());
        if (StringUtils.hasText(wechat.getPrivateKeyPath())) {
            builder.privateKeyFromPath(wechat.getPrivateKeyPath());
        } else {
            builder.privateKey(wechat.getPrivateKey());
        }
        return builder.build();
    }

    private String refundStatus(Status status) {
        if (status == null) {
            return "PROCESSING";
        }
        return switch (status) {
            case SUCCESS, PROCESSING -> status.name();
            case CLOSED, ABNORMAL -> "FAILED";
        };
    }

    private Map<String, Object> refundPayload(Refund refund) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("refundId", refund.getRefundId());
        payload.put("outRefundNo", refund.getOutRefundNo());
        payload.put("transactionId", refund.getTransactionId());
        payload.put("outTradeNo", refund.getOutTradeNo());
        payload.put("status", refund.getStatus());
        payload.put("successTime", refund.getSuccessTime());
        payload.put("createTime", refund.getCreateTime());
        payload.put("userReceivedAccount", refund.getUserReceivedAccount());
        payload.put("channel", refund.getChannel());
        payload.put("amount", refund.getAmount());
        return payload;
    }

    private void assertConfigured(PayProperties.Wechat wechat, String sceneType, String resolvedAppId) {
        if (!isConfigured(wechat, resolvedAppId)) {
            throw new BizException("WECHAT_PAY_CONFIG_MISSING",
                    "微信支付配置不完整" + (StringUtils.hasText(sceneType) ? "，场景：" + sceneType : ""));
        }
    }

    private boolean isConfigured(PayProperties.Wechat wechat, String resolvedAppId) {
        return wechat != null
                && StringUtils.hasText(resolvedAppId)
                && StringUtils.hasText(wechat.getMchId())
                && StringUtils.hasText(wechat.getMerchantSerialNumber())
                && StringUtils.hasText(wechat.getApiV3Key())
                && (StringUtils.hasText(wechat.getPrivateKey()) || StringUtils.hasText(wechat.getPrivateKeyPath()))
                && (!usesPublicKeyMode(wechat) || publicKeyConfigured(wechat));
    }

    private boolean usesPublicKeyMode(PayProperties.Wechat wechat) {
        return wechat != null && (StringUtils.hasText(wechat.getPublicKey())
                || StringUtils.hasText(wechat.getPublicKeyPath())
                || StringUtils.hasText(wechat.getPublicKeyId()));
    }

    private boolean publicKeyConfigured(PayProperties.Wechat wechat) {
        return StringUtils.hasText(wechat.getPublicKeyId())
                && (StringUtils.hasText(wechat.getPublicKey()) || StringUtils.hasText(wechat.getPublicKeyPath()));
    }

    private String configMode(PayProperties.Wechat wechat) {
        return usesPublicKeyMode(wechat) ? "PUBLIC_KEY" : "PLATFORM_CERTIFICATE";
    }

    private String extractPrepayId(String packageValue) {
        if (!StringUtils.hasText(packageValue)) {
            return "";
        }
        return packageValue.replace("prepay_id=", "");
    }

    private OffsetDateTime parseWechatTime(String value) {
        return StringUtils.hasText(value) ? OffsetDateTime.parse(value) : OffsetDateTime.now();
    }

    private String payerIdentity(PaymentRecord record) {
        return StringUtils.hasText(record.getChannelOpenId()) ? record.getChannelOpenId() : record.getPayerId();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new BizException("WECHAT_PAY_JSON_FAILED", "微信支付响应序列化失败");
        }
    }
}
