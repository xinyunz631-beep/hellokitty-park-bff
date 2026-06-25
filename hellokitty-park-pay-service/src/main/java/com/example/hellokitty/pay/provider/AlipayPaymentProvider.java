package com.example.hellokitty.pay.provider;

import com.alipay.api.AlipayApiException;
import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.domain.AlipayTradeCreateModel;
import com.alipay.api.domain.AlipayTradeQueryModel;
import com.alipay.api.internal.util.AlipaySignature;
import com.alipay.api.request.AlipayTradeCreateRequest;
import com.alipay.api.request.AlipayTradeQueryRequest;
import com.alipay.api.response.AlipayTradeCreateResponse;
import com.alipay.api.response.AlipayTradeQueryResponse;
import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.pay.config.PayProperties;
import com.example.hellokitty.pay.domain.PaymentChannel;
import com.example.hellokitty.pay.domain.PaymentRecord;
import com.example.hellokitty.pay.domain.PaymentStatus;
import com.example.hellokitty.pay.dto.PaymentCallbackResult;
import com.example.hellokitty.pay.dto.PaymentQueryResult;
import com.example.hellokitty.pay.dto.RefundRequest;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 支付宝 JSAPI/小程序支付适配器。
 */
@Component
public class AlipayPaymentProvider implements PaymentProvider {

    private static final DateTimeFormatter ALIPAY_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final ZoneId CHINA_ZONE = ZoneId.of("Asia/Shanghai");

    private final PayProperties properties;

    private final ObjectMapper objectMapper;

    public AlipayPaymentProvider(PayProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public PaymentChannel channel() {
        return PaymentChannel.ALIPAY;
    }

    @Override
    public ChannelPrepayResult prepay(PaymentRecord record) {
        if (useMock()) {
            return mockPrepay(record);
        }
        assertConfigured();

        PayProperties.Alipay alipay = properties.getAlipay();
        AlipayClient client = new DefaultAlipayClient(
                alipay.getGatewayUrl(),
                alipay.getAppId(),
                alipay.getPrivateKey(),
                "json",
                alipay.getCharset(),
                alipay.getAlipayPublicKey(),
                alipay.getSignType()
        );

        AlipayTradeCreateModel model = new AlipayTradeCreateModel();
        model.setOutTradeNo(record.getPayNo());
        model.setTotalAmount(toYuan(record.getAmountCent()));
        model.setSubject(record.getSubject());
        model.setBody(record.getDescription());
        model.setBuyerId(payerIdentity(record));
        model.setProductCode("JSAPI_PAY");

        AlipayTradeCreateRequest request = new AlipayTradeCreateRequest();
        request.setNotifyUrl(alipay.getNotifyUrl());
        request.setBizModel(model);

        try {
            AlipayTradeCreateResponse response = client.execute(request);
            if (!response.isSuccess()) {
                throw new BizException("ALIPAY_PREPAY_FAILED",
                        "支付宝预支付失败: " + response.getSubMsg());
            }
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("tradeNo", response.getTradeNo());
            params.put("outTradeNo", response.getOutTradeNo());
            params.put("orderStr", response.getTradeNo());
            return new ChannelPrepayResult(
                    response.getTradeNo(),
                    "",
                    params,
                    response.getBody()
            );
        } catch (AlipayApiException exception) {
            throw new BizException("ALIPAY_PREPAY_ERROR", "调用支付宝预支付失败");
        }
    }

    @Override
    public ChannelRefundResult refund(PaymentRecord record, RefundRequest request) {
        if (useMock()) {
            Map<String, Object> payload = new LinkedHashMap<>();
            String refundId = "dev_alipay_refund_" + request.refundNo();
            payload.put("refundId", refundId);
            payload.put("outRefundNo", request.refundNo());
            payload.put("status", "SUCCESS");
            payload.put("mock", true);
            return new ChannelRefundResult(refundId, request.refundNo(), "SUCCESS", OffsetDateTime.now(), payload, true);
        }
        throw new BizException("ALIPAY_REFUND_UNSUPPORTED", "支付宝退款暂未接入");
    }

    @Override
    public ChannelRefundResult queryRefund(PaymentRecord record, String refundNo) {
        if (useMock()) {
            Map<String, Object> payload = new LinkedHashMap<>();
            String refundId = "dev_alipay_refund_" + refundNo;
            payload.put("refundId", refundId);
            payload.put("outRefundNo", refundNo);
            payload.put("status", "SUCCESS");
            payload.put("mock", true);
            return new ChannelRefundResult(refundId, refundNo, "SUCCESS", OffsetDateTime.now(), payload, true);
        }
        throw new BizException("ALIPAY_REFUND_UNSUPPORTED", "支付宝退款暂未接入");
    }

    @Override
    public PaymentCallbackResult parseCallback(
            HttpServletRequest request,
            String rawBody,
            Map<String, String> formParams
    ) {
        if (useMock()) {
            return mockCallback(formParams);
        }
        assertConfigured();

        PayProperties.Alipay alipay = properties.getAlipay();
        try {
            boolean valid = AlipaySignature.rsaCheckV1(
                    formParams,
                    alipay.getAlipayPublicKey(),
                    alipay.getCharset(),
                    alipay.getSignType()
            );
            if (!valid) {
                throw new BizException("ALIPAY_CALLBACK_SIGNATURE_INVALID", "支付宝支付回调验签失败");
            }
        } catch (AlipayApiException exception) {
            throw new BizException("ALIPAY_CALLBACK_SIGNATURE_ERROR", "支付宝支付回调验签异常");
        }

        String tradeStatus = formParams.getOrDefault("trade_status", "");
        boolean paid = "TRADE_SUCCESS".equals(tradeStatus) || "TRADE_FINISHED".equals(tradeStatus);
        return new PaymentCallbackResult(
                PaymentChannel.ALIPAY,
                formParams.get("out_trade_no"),
                formParams.get("trade_no"),
                yuanToCent(formParams.get("total_amount")),
                paid,
                parseAlipayTime(formParams.get("gmt_payment")),
                toJson(formParams)
        );
    }

    @Override
    public PaymentQueryResult queryStatus(PaymentRecord record) {
        if (useMock()) {
            return new PaymentQueryResult(
                    PaymentChannel.ALIPAY,
                    record.getPayNo(),
                    "dev_alipay_" + record.getPayNo(),
                    record.getAmountCent(),
                    record.getStatus(),
                    record.getPaidAt(),
                    toJson(Map.of("mock", true, "payNo", record.getPayNo(), "status", record.getStatus().name()))
            );
        }
        assertConfigured();

        AlipayTradeQueryModel model = new AlipayTradeQueryModel();
        model.setOutTradeNo(record.getPayNo());
        AlipayTradeQueryRequest request = new AlipayTradeQueryRequest();
        request.setBizModel(model);

        try {
            AlipayTradeQueryResponse response = alipayClient().execute(request);
            if (!response.isSuccess()) {
                throw new BizException("ALIPAY_QUERY_FAILED", "支付宝支付查询失败: " + response.getSubMsg());
            }
            PaymentStatus status = ("TRADE_SUCCESS".equals(response.getTradeStatus())
                    || "TRADE_FINISHED".equals(response.getTradeStatus()))
                    ? PaymentStatus.PAID
                    : record.getStatus();
            return new PaymentQueryResult(
                    PaymentChannel.ALIPAY,
                    response.getOutTradeNo(),
                    response.getTradeNo(),
                    yuanToCent(response.getTotalAmount()),
                    status,
                    response.getSendPayDate() == null
                            ? record.getPaidAt()
                            : response.getSendPayDate().toInstant().atZone(CHINA_ZONE).toOffsetDateTime(),
                    response.getBody()
            );
        } catch (AlipayApiException exception) {
            throw new BizException("ALIPAY_QUERY_ERROR", "调用支付宝支付查询失败");
        }
    }

    private ChannelPrepayResult mockPrepay(PaymentRecord record) {
        Map<String, Object> params = new LinkedHashMap<>();
        String tradeNo = "dev_alipay_" + record.getPayNo();
        params.put("tradeNo", tradeNo);
        params.put("outTradeNo", record.getPayNo());
        params.put("orderStr", tradeNo);
        return new ChannelPrepayResult(tradeNo, "", params, toJson(params));
    }

    private PaymentCallbackResult mockCallback(Map<String, String> formParams) {
        String payNo = formParams.getOrDefault("out_trade_no", formParams.getOrDefault("payNo", ""));
        String tradeNo = formParams.getOrDefault("trade_no", "dev_alipay_" + payNo);
        long amountCent = StringUtils.hasText(formParams.get("total_amount"))
                ? yuanToCent(formParams.get("total_amount"))
                : Long.parseLong(formParams.getOrDefault("amount_cent", "0"));
        return new PaymentCallbackResult(
                PaymentChannel.ALIPAY,
                payNo,
                tradeNo,
                amountCent,
                true,
                OffsetDateTime.now(),
                toJson(formParams)
        );
    }

    private boolean useMock() {
        return properties.isMockEnabled();
    }

    private void assertConfigured() {
        PayProperties.Alipay alipay = properties.getAlipay();
        if (!StringUtils.hasText(alipay.getAppId())
                || !StringUtils.hasText(alipay.getPrivateKey())
                || !StringUtils.hasText(alipay.getAlipayPublicKey())) {
            throw new BizException("ALIPAY_CONFIG_MISSING", "支付宝支付配置不完整");
        }
    }

    private AlipayClient alipayClient() {
        PayProperties.Alipay alipay = properties.getAlipay();
        return new DefaultAlipayClient(
                alipay.getGatewayUrl(),
                alipay.getAppId(),
                alipay.getPrivateKey(),
                "json",
                alipay.getCharset(),
                alipay.getAlipayPublicKey(),
                alipay.getSignType()
        );
    }

    private String toYuan(long amountCent) {
        return BigDecimal.valueOf(amountCent, 2).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    private long yuanToCent(String amount) {
        if (!StringUtils.hasText(amount)) {
            return 0L;
        }
        return new BigDecimal(amount).movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
    }

    private OffsetDateTime parseAlipayTime(String value) {
        if (!StringUtils.hasText(value)) {
            return OffsetDateTime.now();
        }
        LocalDateTime localDateTime = LocalDateTime.parse(value, ALIPAY_TIME_FORMATTER);
        return localDateTime.atZone(CHINA_ZONE).toOffsetDateTime();
    }

    private String payerIdentity(PaymentRecord record) {
        return StringUtils.hasText(record.getChannelOpenId()) ? record.getChannelOpenId() : record.getPayerId();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new BizException("ALIPAY_JSON_FAILED", "支付宝支付报文序列化失败");
        }
    }
}
