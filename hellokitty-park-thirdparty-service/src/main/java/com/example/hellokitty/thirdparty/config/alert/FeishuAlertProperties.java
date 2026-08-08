package com.example.hellokitty.thirdparty.config.alert;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * 飞书机器人告警配置。与 xxl-job 告警同一套机制：
 * 应用机器人（app-id/app-secret）往指定群（receive-id）发 interactive 卡片。
 *
 * <p>凭证默认从 {@code /etc/hellokitty-alerting/feishu.env} 读取（两台 app 主机已预置），
 * 也可由 Nacos/环境变量 FEISHU_APP_ID、FEISHU_APP_SECRET、FEISHU_CHAT_ID 覆盖。</p>
 */
@ConfigurationProperties(prefix = "hellokitty.thirdparty.alert.feishu")
public class FeishuAlertProperties {

    private boolean enabled = false;

    /** 飞书凭证文件，格式与 xxl-job 告警共用（FEISHU_APP_ID/FEISHU_APP_SECRET/FEISHU_CHAT_ID）。 */
    private String configFile = "/etc/hellokitty-alerting/feishu.env";

    private String baseUrl = "https://open.feishu.cn/open-apis";

    private String appId = "";

    private String appSecret = "";

    private String receiveId = "";

    private String receiveIdType = "chat_id";

    /** 告警标题前缀，用于卡片底部署名。 */
    private String titlePrefix = "【HelloKitty三方接口告警】";

    /** 环境名，展示在卡片标题和字段里（UAT 改为 UAT）。 */
    private String envName = "PROD";

    /** 同类错误抑制窗口：窗口内重复错误只计数不重复发送。 */
    private int muteMinutes = 10;

    private Duration requestTimeout = Duration.ofSeconds(10);

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getConfigFile() {
        return configFile;
    }

    public void setConfigFile(String configFile) {
        this.configFile = configFile;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getAppSecret() {
        return appSecret;
    }

    public void setAppSecret(String appSecret) {
        this.appSecret = appSecret;
    }

    public String getReceiveId() {
        return receiveId;
    }

    public void setReceiveId(String receiveId) {
        this.receiveId = receiveId;
    }

    public String getReceiveIdType() {
        return receiveIdType;
    }

    public void setReceiveIdType(String receiveIdType) {
        this.receiveIdType = receiveIdType;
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

    public Duration getRequestTimeout() {
        return requestTimeout;
    }

    public void setRequestTimeout(Duration requestTimeout) {
        this.requestTimeout = requestTimeout;
    }
}
