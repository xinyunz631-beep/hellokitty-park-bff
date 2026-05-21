package com.example.hellokitty.pay.provider;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.pay.config.PayProperties;
import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentRecord;
import com.example.hellokitty.pay.domain.PaymentStatus;
import com.example.hellokitty.pay.dto.PaymentCallbackResult;
import com.example.hellokitty.pay.dto.PaymentQueryResult;
import com.wechat.pay.java.core.Config;
import com.wechat.pay.java.core.RSAAutoCertificateConfig;
import com.wechat.pay.java.core.notification.AutoCertificateNotificationConfig;
import com.wechat.pay.java.core.notification.NotificationParser;
import com.wechat.pay.java.core.notification.RequestParam;
import com.wechat.pay.java.service.payments.jsapi.JsapiServiceExtension;
import com.wechat.pay.java.service.payments.jsapi.model.Amount;
import com.wechat.pay.java.service.payments.jsapi.model.Payer;
import com.wechat.pay.java.service.payments.jsapi.model.PrepayWithRequestPaymentResponse;
import com.wechat.pay.java.service.payments.jsapi.model.QueryOrderByOutTradeNoRequest;
import com.wechat.pay.java.service.payments.model.Transaction;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 微信支付 JSAPI/小程序支付适配器。
 */
@Component
public class WechatPaymentProvider implements PaymentProvider {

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
        if (useMock()) {
            return mockPrepay(record);
        }
        assertConfigured();

        PayProperties.Wechat wechat = properties.getWechat();
        JsapiServiceExtension service = new JsapiServiceExtension.Builder()
                .config(wechatConfig())
                .build();

        com.wechat.pay.java.service.payments.jsapi.model.PrepayRequest request =
                new com.wechat.pay.java.service.payments.jsapi.model.PrepayRequest();
        request.setAppid(wechat.getAppId());
        request.setMchid(wechat.getMchId());
        request.setDescription(record.getSubject());
        request.setOutTradeNo(record.getPayNo());
        request.setNotifyUrl(wechat.getNotifyUrl());

        Amount amount = new Amount();
        amount.setTotal(Math.toIntExact(record.getAmountCent()));
        amount.setCurrency(record.getCurrency());
        request.setAmount(amount);

        Payer payer = new Payer();
        payer.setOpenid(payerIdentity(record));
        request.setPayer(payer);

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

    @Override
    public PaymentCallbackResult parseCallback(
            HttpServletRequest request,
            String rawBody,
            Map<String, String> formParams
    ) {
        if (useMock()) {
            return mockCallback(rawBody);
        }
        assertConfigured();

        RequestParam requestParam = new RequestParam.Builder()
                .serialNumber(request.getHeader("Wechatpay-Serial"))
                .nonce(request.getHeader("Wechatpay-Nonce"))
                .signature(request.getHeader("Wechatpay-Signature"))
                .timestamp(request.getHeader("Wechatpay-Timestamp"))
                .signType(request.getHeader("Wechatpay-Signature-Type"))
                .body(rawBody)
                .build();

        NotificationParser parser = new NotificationParser(notificationConfig());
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

    @Override
    public PaymentQueryResult queryStatus(PaymentRecord record) {
        if (useMock()) {
            return new PaymentQueryResult(
                    PaymentChannel.WECHAT,
                    record.getPayNo(),
                    "dev_wechat_" + record.getPayNo(),
                    record.getAmountCent(),
                    record.getStatus(),
                    record.getPaidAt(),
                    toJson(Map.of("mock", true, "payNo", record.getPayNo(), "status", record.getStatus().name()))
            );
        }
        assertConfigured();

        QueryOrderByOutTradeNoRequest request = new QueryOrderByOutTradeNoRequest();
        request.setMchid(properties.getWechat().getMchId());
        request.setOutTradeNo(record.getPayNo());
        Transaction transaction = new JsapiServiceExtension.Builder()
                .config(wechatConfig())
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

    private Config wechatConfig() {
        PayProperties.Wechat wechat = properties.getWechat();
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

    private AutoCertificateNotificationConfig notificationConfig() {
        PayProperties.Wechat wechat = properties.getWechat();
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

    private ChannelPrepayResult mockPrepay(PaymentRecord record) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("appId", "wx-dev-app");
        params.put("timeStamp", String.valueOf(System.currentTimeMillis() / 1000));
        params.put("nonceStr", "dev-nonce-" + record.getPayNo());
        params.put("package", "prepay_id=dev_" + record.getPayNo());
        params.put("signType", "RSA");
        params.put("paySign", "dev-pay-sign");
        return new ChannelPrepayResult("", "dev_" + record.getPayNo(), params, toJson(params));
    }

    private PaymentCallbackResult mockCallback(String rawBody) {
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            String payNo = root.path("out_trade_no").asText(root.path("payNo").asText());
            String tradeNo = root.path("transaction_id").asText("dev_wechat_" + payNo);
            long amountCent = root.path("amount_cent").asLong(root.path("amount").path("total").asLong(0));
            return new PaymentCallbackResult(
                    PaymentChannel.WECHAT,
                    payNo,
                    tradeNo,
                    amountCent,
                    true,
                    OffsetDateTime.now(),
                    rawBody
            );
        } catch (JacksonException exception) {
            throw new BizException("WECHAT_PAY_CALLBACK_INVALID", "微信支付回调报文格式不正确");
        }
    }

    private boolean useMock() {
        return properties.isMockEnabled();
    }

    private void assertConfigured() {
        PayProperties.Wechat wechat = properties.getWechat();
        if (!StringUtils.hasText(wechat.getAppId())
                || !StringUtils.hasText(wechat.getMchId())
                || !StringUtils.hasText(wechat.getMerchantSerialNumber())
                || !StringUtils.hasText(wechat.getApiV3Key())
                || (!StringUtils.hasText(wechat.getPrivateKey()) && !StringUtils.hasText(wechat.getPrivateKeyPath()))) {
            throw new BizException("WECHAT_PAY_CONFIG_MISSING", "微信支付配置不完整");
        }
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
        } catch (JacksonException exception) {
            throw new BizException("WECHAT_PAY_JSON_FAILED", "微信支付响应序列化失败");
        }
    }
}
