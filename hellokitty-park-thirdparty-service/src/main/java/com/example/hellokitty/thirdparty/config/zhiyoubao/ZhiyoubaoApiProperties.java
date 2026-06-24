package com.example.hellokitty.thirdparty.config.zhiyoubao;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 智游宝/票务宝发码验码接口配置。
 *
 * <p>真实网关地址、企业码、用户名和私钥必须放在 Nacos 配置中。</p>
 */
@ConfigurationProperties(prefix = "hellokitty.thirdparty.zhiyoubao")
public class ZhiyoubaoApiProperties {

    private boolean enabled = false;

    private String gatewayUrl = "";

    private String corpCode = "";

    private String username = "";

    private String privateKey = "";

    private String application = "SendCode";

    private String orderStatusCallbackUrl = "";

    private Duration connectTimeout = Duration.ofSeconds(3);

    private Duration readTimeout = Duration.ofSeconds(10);

    private Verification verification = new Verification();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getGatewayUrl() {
        return gatewayUrl;
    }

    public void setGatewayUrl(String gatewayUrl) {
        this.gatewayUrl = gatewayUrl;
    }

    public String getCorpCode() {
        return corpCode;
    }

    public void setCorpCode(String corpCode) {
        this.corpCode = corpCode;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPrivateKey() {
        return privateKey;
    }

    public void setPrivateKey(String privateKey) {
        this.privateKey = privateKey;
    }

    public String getApplication() {
        return application;
    }

    public void setApplication(String application) {
        this.application = application;
    }

    public String getOrderStatusCallbackUrl() {
        return orderStatusCallbackUrl;
    }

    public void setOrderStatusCallbackUrl(String orderStatusCallbackUrl) {
        this.orderStatusCallbackUrl = orderStatusCallbackUrl;
    }

    public Duration getConnectTimeout() {
        return connectTimeout;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getReadTimeout() {
        return readTimeout;
    }

    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }

    public Verification getVerification() {
        return verification;
    }

    public void setVerification(Verification verification) {
        this.verification = verification;
    }

    public static class Verification {

        private String transactionName = "CHECK_STATUS_QUERY_REQ";

        private String payloadTemplate =
                "<orderRequest><order><orderCode>${couponCode}</orderCode></order></orderRequest>";

        public String getTransactionName() {
            return transactionName;
        }

        public void setTransactionName(String transactionName) {
            this.transactionName = transactionName;
        }

        public String getPayloadTemplate() {
            return payloadTemplate;
        }

        public void setPayloadTemplate(String payloadTemplate) {
            this.payloadTemplate = payloadTemplate;
        }
    }
}
