package com.example.hellokitty.xxljob.alert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 从受限配置文件或环境变量读取飞书凭证。
 */
@Component
public class FeishuCredentialResolver {

    private static final Logger log = LoggerFactory.getLogger(FeishuCredentialResolver.class);

    private final XxlJobAlertProperties properties;

    public FeishuCredentialResolver(XxlJobAlertProperties properties) {
        this.properties = properties;
    }

    public Optional<FeishuCredentials> resolve() {
        XxlJobAlertProperties.Feishu feishu = properties.getFeishu();
        Map<String, String> fileValues = loadFileValues(feishu.getConfigFile());
        String appId = firstText(feishu.getAppId(), fileValues.get("FEISHU_APP_ID"), System.getenv("FEISHU_APP_ID"));
        String appSecret = firstText(
                feishu.getAppSecret(),
                fileValues.get("FEISHU_APP_SECRET"),
                System.getenv("FEISHU_APP_SECRET")
        );
        String receiveId = firstText(
                feishu.getReceiveId(),
                fileValues.get("FEISHU_CHAT_ID"),
                fileValues.get("FEISHU_RECEIVE_ID"),
                System.getenv("FEISHU_CHAT_ID"),
                System.getenv("FEISHU_RECEIVE_ID")
        );
        String receiveIdType = firstText(
                feishu.getReceiveIdType(),
                fileValues.get("FEISHU_RECEIVE_ID_TYPE"),
                System.getenv("FEISHU_RECEIVE_ID_TYPE"),
                "chat_id"
        );
        if (!hasText(appId) || !hasText(appSecret) || !hasText(receiveId)) {
            return Optional.empty();
        }
        return Optional.of(new FeishuCredentials(appId, appSecret, receiveId, receiveIdType));
    }

    private Map<String, String> loadFileValues(String configFile) {
        if (!hasText(configFile)) {
            return Map.of();
        }
        Path path = Path.of(configFile);
        if (!Files.exists(path)) {
            return Map.of();
        }
        Map<String, String> values = new HashMap<>();
        try {
            for (String rawLine : Files.readAllLines(path)) {
                String line = rawLine.trim();
                if (line.isEmpty() || line.startsWith("#") || !line.contains("=")) {
                    continue;
                }
                int index = line.indexOf('=');
                String key = line.substring(0, index).trim();
                String value = stripQuotes(line.substring(index + 1).trim());
                values.put(key, value);
            }
        } catch (IOException exception) {
            log.warn("xxl.job.alert.feishu.config.read.failed path={} errorType={} error={}",
                    configFile, exception.getClass().getSimpleName(), exception.getMessage());
        }
        return values;
    }

    private String stripQuotes(String value) {
        if (value.length() >= 2
                && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
