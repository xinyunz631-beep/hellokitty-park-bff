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

    private Wechat wechat = new Wechat();

    private Map<String, Wechat> scenes = new LinkedHashMap<>();

    private Alipay alipay = new Alipay();

    private OrderMq orderMq = new OrderMq();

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
        Wechat baseWechat = resolveWechatVariant(wechat, wechat.getActiveApp());
        String normalized = normalizeSceneType(sceneType);
        if (!normalized.isEmpty() && scenes != null && scenes.containsKey(normalized)) {
            Wechat sceneWechat = scenes.get(normalized);
            String activeApp = firstText(sceneWechat.getActiveApp(), wechat.getActiveApp());
            return baseWechat.merge(resolveWechatVariant(sceneWechat, activeApp));
        }
        return baseWechat;
    }

    public List<Wechat> wechatCandidates() {
        List<Wechat> candidates = new ArrayList<>();
        candidates.add(resolveWechat(null));
        addWechatVariants(candidates, wechat, wechat.getActiveApp());
        if (scenes != null) {
            scenes.values().forEach(sceneWechat -> {
                String activeApp = firstText(sceneWechat.getActiveApp(), wechat.getActiveApp());
                candidates.add(resolveWechat(null).merge(resolveWechatVariant(sceneWechat, activeApp)));
                for (Wechat sceneVariant : wechatVariants(sceneWechat)) {
                    candidates.add(resolveWechat(null).merge(sceneVariant));
                }
            });
        }
        return candidates;
    }

    private String normalizeSceneType(String sceneType) {
        return sceneType == null ? "" : sceneType.trim().toUpperCase(Locale.ROOT);
    }

    private Wechat resolveWechatVariant(Wechat source, String activeApp) {
        if (source == null) {
            return new Wechat();
        }
        String normalizedActiveApp = firstText(activeApp, source.getActiveApp());
        if (!normalizedActiveApp.isBlank()) {
            Wechat variant = findWechatVariant(source, normalizedActiveApp);
            if (variant != null) {
                return source.merge(variant);
            }
            if (source.getApps() != null && !source.getApps().isEmpty()) {
                return new Wechat();
            }
        }
        return source;
    }

    private void addWechatVariants(List<Wechat> candidates, Wechat source, String activeApp) {
        Wechat activeVariant = resolveWechatVariant(source, activeApp);
        candidates.add(activeVariant);
        candidates.addAll(wechatVariants(source));
    }

    private List<Wechat> wechatVariants(Wechat source) {
        List<Wechat> variants = new ArrayList<>();
        if (source == null || source.getApps() == null) {
            return variants;
        }
        for (Wechat app : source.getApps()) {
            if (app != null) {
                variants.add(source.merge(app));
            }
        }
        return variants;
    }

    private Wechat findWechatVariant(Wechat source, String aliasOrAppId) {
        if (source == null || aliasOrAppId == null || aliasOrAppId.isBlank() || source.getApps() == null) {
            return null;
        }
        for (Wechat app : source.getApps()) {
            if (app == null) {
                continue;
            }
            if (aliasOrAppId.equals(app.getName()) || aliasOrAppId.equals(app.getAppId())) {
                return app;
            }
        }
        return null;
    }

    private String firstText(String candidate, String fallback) {
        return candidate == null || candidate.isBlank() ? fallback : candidate;
    }

    /**
     * 微信支付配置。
     */
    public static class Wechat {

        private String name = "";

        private String activeApp = "";

        private String appId = "";

        private String mchId = "";

        private String merchantSerialNumber = "";

        private String privateKey = "";

        private String privateKeyPath = "";

        private String publicKey = "";

        private String publicKeyPath = "";

        private String publicKeyId = "";

        private String apiV3Key = "";

        private String notifyUrl = "";

        private List<Wechat> apps = new ArrayList<>();

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getActiveApp() {
            return activeApp;
        }

        public void setActiveApp(String activeApp) {
            this.activeApp = activeApp;
        }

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

        public String getPublicKey() {
            return publicKey;
        }

        public void setPublicKey(String publicKey) {
            this.publicKey = publicKey;
        }

        public String getPublicKeyPath() {
            return publicKeyPath;
        }

        public void setPublicKeyPath(String publicKeyPath) {
            this.publicKeyPath = publicKeyPath;
        }

        public String getPublicKeyId() {
            return publicKeyId;
        }

        public void setPublicKeyId(String publicKeyId) {
            this.publicKeyId = publicKeyId;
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

        public List<Wechat> getApps() {
            return apps;
        }

        public void setApps(List<Wechat> apps) {
            this.apps = apps == null ? new ArrayList<>() : apps;
        }

        private Wechat merge(Wechat override) {
            if (override == null) {
                return this;
            }
            Wechat merged = new Wechat();
            merged.setName(firstText(override.getName(), name));
            merged.setActiveApp(firstText(override.getActiveApp(), activeApp));
            merged.setAppId(firstText(override.getAppId(), appId));
            merged.setMchId(firstText(override.getMchId(), mchId));
            merged.setMerchantSerialNumber(firstText(override.getMerchantSerialNumber(), merchantSerialNumber));
            merged.setPrivateKey(firstText(override.getPrivateKey(), privateKey));
            merged.setPrivateKeyPath(firstText(override.getPrivateKeyPath(), privateKeyPath));
            merged.setPublicKey(firstText(override.getPublicKey(), publicKey));
            merged.setPublicKeyPath(firstText(override.getPublicKeyPath(), publicKeyPath));
            merged.setPublicKeyId(firstText(override.getPublicKeyId(), publicKeyId));
            merged.setApiV3Key(firstText(override.getApiV3Key(), apiV3Key));
            merged.setNotifyUrl(firstText(override.getNotifyUrl(), notifyUrl));
            merged.setApps(override.getApps().isEmpty() ? apps : override.getApps());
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
