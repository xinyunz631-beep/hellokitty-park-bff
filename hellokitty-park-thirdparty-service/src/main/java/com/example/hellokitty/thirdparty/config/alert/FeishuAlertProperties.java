package com.example.hellokitty.thirdparty.config.alert;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 飞书机器人告警配置。
 *
 * <p>webhook 真实值和签名 secret 必须放在 Nacos 的
 * {@code hellokitty-park-thirdparty-service.yaml} 或环境变量中。</p>
 */
@ConfigurationProperties(prefix = "hellokitty.thirdparty.alert.feishu")
public class FeishuAlertProperties {

    private boolean enabled = false;

    /** 飞书自定义机器人 webhook 地址。 */
    private String webhookUrl = "";

    /** 机器人开启签名校验时配置；未开启留空。 */
    private String secret = "";

    /** 告警标题前缀，用于卡片底部署名。 */
    private String titlePrefix = "【HelloKitty三方接口告警】";

    /** 环境名，展示在卡片标题和字段里（UAT 改为 UAT）。 */
    private String envName = "PROD";

    /** 同类错误抑制窗口：窗口内重复错误只计数不重复发送。 */
    private int muteMinutes = 10;

    private Duration connectTimeout = Duration.ofSeconds(3);

    private Duration readTimeout = Duration.ofSeconds(5);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getWebhookUrl() {
        return webhookUrl;
    }

    public void setWebhookUrl(String webhookUrl) {
        this.webhookUrl = webhookUrl;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getTitlePrefix() {
        return titlePrefix;
    }

    public void setTitlePrefix(String titlePrefix) {
        this.titlePrefix = titlePrefix;
    }

    public String getEnvName() {
        return envName;
    }

    public void setEnvName(String envName) {
        this.envName = envName;
    }

    public int getMuteMinutes() {
        return muteMinutes;
    }

    public void setMuteMinutes(int muteMinutes) {
        this.muteMinutes = muteMinutes;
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
}
