package com.example.hellokitty.pay.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 支付服务配置。
 */
@ConfigurationProperties(prefix = "hellokitty.pay")
public class PayProperties {

    /**
     * 开发环境是否启用支付渠道模拟响应。
     */
    private boolean mockEnabled = true;

    private Wechat wechat = new Wechat();

    private Map<String, Wechat> scenes = new LinkedHashMap<>();

    private Alipay alipay = new Alipay();

    private OrderMq orderMq = new OrderMq();

    public boolean isMockEnabled() {
        return mockEnabled;
    }

    public void setMockEnabled(boolean mockEnabled) {
        this.mockEnabled = mockEnabled;
    }

    public Wechat getWechat() {
        return wechat;
    }

    public void setWechat(Wechat wechat) {
        this.wechat = wechat;
    }

    public Map<String, Wechat> getScenes() {
        return scenes;
    }

    public void setScenes(Map<String, Wechat> scenes) {
        this.scenes = scenes;
    }

    public Alipay getAlipay() {
        return alipay;
    }

    public void setAlipay(Alipay alipay) {
        this.alipay = alipay;
    }

    public OrderMq getOrderMq() {
        return orderMq;
    }

    public void setOrderMq(OrderMq orderMq) {
        this.orderMq = orderMq;
    }

    public Wechat resolveWechat(String sceneType) {
        String normalized = normalizeSceneType(sceneType);
        if (!normalized.isEmpty() && scenes != null && scenes.containsKey(normalized)) {
            return wechat.merge(scenes.get(normalized));
        }
        return wechat;
    }

    public List<Wechat> wechatCandidates() {
        List<Wechat> candidates = new ArrayList<>();
        candidates.add(wechat);
        if (scenes != null) {
            scenes.values().forEach(sceneWechat -> candidates.add(wechat.merge(sceneWechat)));
        }
        return candidates;
    }

    private String normalizeSceneType(String sceneType) {
        return sceneType == null ? "" : sceneType.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * 微信支付配置。
     */
    public static class Wechat {

        private String appId = "";

        private String mchId = "";

        private String merchantSerialNumber = "";

        private String privateKey = "";

        private String privateKeyPath = "";

        private String apiV3Key = "";

        private String notifyUrl = "";

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getMchId() {
            return mchId;
        }

        public void setMchId(String mchId) {
            this.mchId = mchId;
        }

        public String getMerchantSerialNumber() {
            return merchantSerialNumber;
        }

        public void setMerchantSerialNumber(String merchantSerialNumber) {
            this.merchantSerialNumber = merchantSerialNumber;
        }

        public String getPrivateKey() {
            return privateKey;
        }

        public void setPrivateKey(String privateKey) {
            this.privateKey = privateKey;
        }

        public String getPrivateKeyPath() {
            return privateKeyPath;
        }

        public void setPrivateKeyPath(String privateKeyPath) {
            this.privateKeyPath = privateKeyPath;
        }

        public String getApiV3Key() {
            return apiV3Key;
        }

        public void setApiV3Key(String apiV3Key) {
            this.apiV3Key = apiV3Key;
        }

        public String getNotifyUrl() {
            return notifyUrl;
        }

        public void setNotifyUrl(String notifyUrl) {
            this.notifyUrl = notifyUrl;
        }

        private Wechat merge(Wechat override) {
            if (override == null) {
                return this;
            }
            Wechat merged = new Wechat();
            merged.setAppId(firstText(override.getAppId(), appId));
            merged.setMchId(firstText(override.getMchId(), mchId));
            merged.setMerchantSerialNumber(firstText(override.getMerchantSerialNumber(), merchantSerialNumber));
            merged.setPrivateKey(firstText(override.getPrivateKey(), privateKey));
            merged.setPrivateKeyPath(firstText(override.getPrivateKeyPath(), privateKeyPath));
            merged.setApiV3Key(firstText(override.getApiV3Key(), apiV3Key));
            merged.setNotifyUrl(firstText(override.getNotifyUrl(), notifyUrl));
            return merged;
        }

        private String firstText(String candidate, String fallback) {
            return candidate == null || candidate.isBlank() ? fallback : candidate;
        }
    }

    /**
     * 支付宝支付配置。
     */
    public static class Alipay {

        private String appId = "";

        private String privateKey = "";

        private String alipayPublicKey = "";

        private String gatewayUrl = "https://openapi.alipay.com/gateway.do";

        private String notifyUrl = "http://localhost:8084/api/pay/callback/alipay";

        private String charset = "UTF-8";

        private String signType = "RSA2";

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getPrivateKey() {
            return privateKey;
        }

        public void setPrivateKey(String privateKey) {
            this.privateKey = privateKey;
        }

        public String getAlipayPublicKey() {
            return alipayPublicKey;
        }

        public void setAlipayPublicKey(String alipayPublicKey) {
            this.alipayPublicKey = alipayPublicKey;
        }

        public String getGatewayUrl() {
            return gatewayUrl;
        }

        public void setGatewayUrl(String gatewayUrl) {
            this.gatewayUrl = gatewayUrl;
        }

        public String getNotifyUrl() {
            return notifyUrl;
        }

        public void setNotifyUrl(String notifyUrl) {
            this.notifyUrl = notifyUrl;
        }

        public String getCharset() {
            return charset;
        }

        public void setCharset(String charset) {
            this.charset = charset;
        }

        public String getSignType() {
            return signType;
        }

        public void setSignType(String signType) {
            this.signType = signType;
        }
    }

    /**
     * 支付成功后发送给订单服务的 MQ 配置。
     */
    public static class OrderMq {

        private String exchange = "hellokitty.order.exchange";

        private String paymentPaidRoutingKey = "order.payment.paid";

        public String getExchange() {
            return exchange;
        }

        public void setExchange(String exchange) {
            this.exchange = exchange;
        }

        public String getPaymentPaidRoutingKey() {
            return paymentPaidRoutingKey;
        }

        public void setPaymentPaidRoutingKey(String paymentPaidRoutingKey) {
            this.paymentPaidRoutingKey = paymentPaidRoutingKey;
        }
    }
}
