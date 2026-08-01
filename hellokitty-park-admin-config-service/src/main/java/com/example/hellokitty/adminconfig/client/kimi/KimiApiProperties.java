package com.example.hellokitty.adminconfig.client.kimi;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Kimi(Moonshot) AI 智能配置接口配置。
 *
 * <p>真实 API Key 必须放在 Nacos 配置中，不写入代码仓库。</p>
 */
@ConfigurationProperties(prefix = "hellokitty.admin.ai.kimi")
public class KimiApiProperties {

    private boolean enabled = false;

    private String baseUrl = "https://api.moonshot.cn";

    private String apiKey = "";

    private String model = "kimi-k2-0905-preview";

    /**
     * 带图片解析时使用的视觉模型，默认智谱 glm-4v-plus。
     */
    private String visionModel = "glm-4v-plus";

    /**
     * 聊天补全接口路径，拼在 base-url 后；智谱等 OpenAI 兼容端点可配 /chat/completions。
     */
    private String chatPath = "/v1/chat/completions";

    /**
     * 采样温度；部分端点/模型（如 k3）仅允许 1，可用环境变量覆盖。
     */
    private Double temperature = 1.0;

    private Duration connectTimeout = Duration.ofSeconds(5);

    private Duration readTimeout = Duration.ofSeconds(60);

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

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getModel() {
        return model;
    }

    public void setModel(String model) {
        this.model = model;
    }

    public String getVisionModel() {
        return visionModel;
    }

    public void setVisionModel(String visionModel) {
        this.visionModel = visionModel;
    }

    public String getChatPath() {
        return chatPath;
    }

    public void setChatPath(String chatPath) {
        this.chatPath = chatPath;
    }

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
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
