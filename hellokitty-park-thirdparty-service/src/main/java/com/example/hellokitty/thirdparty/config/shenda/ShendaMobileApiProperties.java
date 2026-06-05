package com.example.hellokitty.thirdparty.config.shenda;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 深大/HS mobileapi 接口配置。
 *
 * <p>生产和 UAT 环境的真实值必须放在 Nacos 的
 * {@code hellokitty-park-thirdparty-service.yaml} 中。</p>
 */
@ConfigurationProperties(prefix = "hellokitty.thirdparty.shenda")
public class ShendaMobileApiProperties {

    private boolean enabled = false;

    private String baseUrl = "";

    private String username = "";

    private String password = "";

    private Duration tokenTtl = Duration.ofMinutes(25);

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

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public Duration getTokenTtl() {
        return tokenTtl;
    }

    public void setTokenTtl(Duration tokenTtl) {
        this.tokenTtl = tokenTtl;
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
     * 深大接口路径。不同环境可能存在 /control/mobileapi 和 /mobileapi/control 差异，
     * 必须在 Nacos 中明确配置。
     */
    public static class Endpoints {

        private String login = "";

        private String tryCalcOrder = "";

        private String confirmOrder = "";

        private String tryCalcReturnGoods = "";

        private String confirmReturnGoods = "";

        public String getLogin() {
            return login;
        }

        public void setLogin(String login) {
            this.login = login;
        }

        public String getTryCalcOrder() {
            return tryCalcOrder;
        }

        public void setTryCalcOrder(String tryCalcOrder) {
            this.tryCalcOrder = tryCalcOrder;
        }

        public String getConfirmOrder() {
            return confirmOrder;
        }

        public void setConfirmOrder(String confirmOrder) {
            this.confirmOrder = confirmOrder;
        }

        public String getTryCalcReturnGoods() {
            return tryCalcReturnGoods;
        }

        public void setTryCalcReturnGoods(String tryCalcReturnGoods) {
            this.tryCalcReturnGoods = tryCalcReturnGoods;
        }

        public String getConfirmReturnGoods() {
            return confirmReturnGoods;
        }

        public void setConfirmReturnGoods(String confirmReturnGoods) {
            this.confirmReturnGoods = confirmReturnGoods;
        }
    }
}
