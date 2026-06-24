package com.example.hellokitty.thirdparty.config.shenda;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 深大接口配置。
 *
 * <p>生产和 UAT 环境的真实值必须放在 Nacos 的
 * {@code hellokitty-park-thirdparty-service.yaml} 中。</p>
 */
@ConfigurationProperties(prefix = "hellokitty.thirdparty.shenda")
public class ShendaMobileApiProperties {

    private boolean enabled = false;

    private String baseUrl = "";

    private String basicDataBaseUrl = "";

    private String signKey = "";

    private String methodDataType = "JSON";

    private Duration connectTimeout = Duration.ofSeconds(3);

    private Duration readTimeout = Duration.ofSeconds(10);

    private Endpoints endpoints = new Endpoints();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getBasicDataBaseUrl() {
        return basicDataBaseUrl;
    }

    public void setBasicDataBaseUrl(String basicDataBaseUrl) {
        this.basicDataBaseUrl = basicDataBaseUrl;
    }

    public String getSignKey() {
        return signKey;
    }

    public void setSignKey(String signKey) {
        this.signKey = signKey;
    }

    public String getMethodDataType() {
        return methodDataType;
    }

    public void setMethodDataType(String methodDataType) {
        this.methodDataType = methodDataType;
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

    public Endpoints getEndpoints() {
        return endpoints;
    }

    public void setEndpoints(Endpoints endpoints) {
        this.endpoints = endpoints;
    }

    /**
     * 深大接口路径。基础数据和零售单据上报接口由甲方环境分别提供，必须在 Nacos 中明确配置。
     */
    public static class Endpoints {

        private String method = "";

        private String billUpload = "";

        public String getMethod() {
            return method;
        }

        public void setMethod(String method) {
            this.method = method;
        }

        public String getBillUpload() {
            return billUpload;
        }

        public void setBillUpload(String billUpload) {
            this.billUpload = billUpload;
        }
    }
}
