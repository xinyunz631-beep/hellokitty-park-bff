package com.example.hellokitty.thirdparty.config.wechat;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 微信小程序订阅消息的凭证、模板 allowlist 和 HTTP 配置。
 *
 * <p>所有凭证、外部 URL、超时和订阅模板定义都从 Nacos/环境变量读取。</p>
 */
@ConfigurationProperties(prefix = "hellokitty.thirdparty.wechat.mini-program")
public class WechatMiniProgramProperties {

    private boolean enabled;

    private String stableTokenUrl = "";

    private String subscribeMessageSendUrl = "";

    private Duration connectTimeout;

    private Duration readTimeout;

    private Duration tokenRefreshMargin;

    private List<AppCredential> apps = new ArrayList<>();

    private Map<String, SubscribeTemplate> templates = new LinkedHashMap<>();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getStableTokenUrl() {
        return stableTokenUrl;
    }

    public void setStableTokenUrl(String stableTokenUrl) {
        this.stableTokenUrl = stableTokenUrl;
    }

    public String getSubscribeMessageSendUrl() {
        return subscribeMessageSendUrl;
    }

    public void setSubscribeMessageSendUrl(String subscribeMessageSendUrl) {
        this.subscribeMessageSendUrl = subscribeMessageSendUrl;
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

    public Duration getTokenRefreshMargin() {
        return tokenRefreshMargin;
    }

    public void setTokenRefreshMargin(Duration tokenRefreshMargin) {
        this.tokenRefreshMargin = tokenRefreshMargin;
    }

    public List<AppCredential> getApps() {
        return apps;
    }

    public void setApps(List<AppCredential> apps) {
        this.apps = apps == null ? new ArrayList<>() : apps;
    }

    public Map<String, SubscribeTemplate> getTemplates() {
        return templates;
    }

    public void setTemplates(Map<String, SubscribeTemplate> templates) {
        this.templates = templates == null ? new LinkedHashMap<>() : templates;
    }

    public static class AppCredential {

        private String appId = "";

        private String appSecret = "";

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
    }

    public static class SubscribeTemplate {

        private String templateId = "";

        private String page = "";

        private String miniprogramState = "";

        private String lang = "";

        private List<String> allowedDataFields = new ArrayList<>();

        private List<String> requiredDataFields = new ArrayList<>();

        public String getTemplateId() {
            return templateId;
        }

        public void setTemplateId(String templateId) {
            this.templateId = templateId;
        }

        public String getPage() {
            return page;
        }

        public void setPage(String page) {
            this.page = page;
        }

        public String getMiniprogramState() {
            return miniprogramState;
        }

        public void setMiniprogramState(String miniprogramState) {
            this.miniprogramState = miniprogramState;
        }

        public String getLang() {
            return lang;
        }

        public void setLang(String lang) {
            this.lang = lang;
        }

        public List<String> getAllowedDataFields() {
            return allowedDataFields;
        }

        public void setAllowedDataFields(List<String> allowedDataFields) {
            this.allowedDataFields = allowedDataFields == null ? new ArrayList<>() : allowedDataFields;
        }

        public List<String> getRequiredDataFields() {
            return requiredDataFields;
        }

        public void setRequiredDataFields(List<String> requiredDataFields) {
            this.requiredDataFields = requiredDataFields == null ? new ArrayList<>() : requiredDataFields;
        }
    }
}
