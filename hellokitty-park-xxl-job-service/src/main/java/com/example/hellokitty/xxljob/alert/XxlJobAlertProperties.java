package com.example.hellokitty.xxljob.alert;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * XXL-JOB 执行结果告警配置。
 */
@ConfigurationProperties(prefix = "hellokitty.xxl-job.alert")
public class XxlJobAlertProperties {

    private boolean enabled = true;

    private String environment = "PROD";

    private final Mq mq = new Mq();

    private final Feishu feishu = new Feishu();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getEnvironment() {
        return environment;
    }

    public void setEnvironment(String environment) {
        this.environment = environment;
    }

    public Mq getMq() {
        return mq;
    }

    public Feishu getFeishu() {
        return feishu;
    }

    public static class Mq {

        private String exchange = "hellokitty.alert.exchange";

        private String routingKey = "alert.xxl-job.execution";

        private String queue = "hellokitty.alert.feishu.xxl-job.queue";

        public String getExchange() {
            return exchange;
        }

        public void setExchange(String exchange) {
            this.exchange = exchange;
        }

        public String getRoutingKey() {
            return routingKey;
        }

        public void setRoutingKey(String routingKey) {
            this.routingKey = routingKey;
        }

        public String getQueue() {
            return queue;
        }

        public void setQueue(String queue) {
            this.queue = queue;
        }
    }

    public static class Feishu {

        private boolean enabled = true;

        private String configFile = "/etc/hellokitty-alerting/feishu.env";

        private String baseUrl = "https://open.feishu.cn/open-apis";

        private String appId = "";

        private String appSecret = "";

        private String receiveId = "";

        private String receiveIdType = "chat_id";

        private Duration timeout = Duration.ofSeconds(10);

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

        public Duration getTimeout() {
            return timeout;
        }

        public void setTimeout(Duration timeout) {
            this.timeout = timeout;
        }
    }
}
