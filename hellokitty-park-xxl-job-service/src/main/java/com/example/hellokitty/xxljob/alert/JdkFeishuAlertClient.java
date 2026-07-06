package com.example.hellokitty.xxljob.alert;

import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * 使用 JDK HTTP 客户端发送飞书卡片。
 */
@Component
public class JdkFeishuAlertClient implements FeishuAlertClient {

    private final ObjectMapper objectMapper;

    private final XxlJobAlertProperties properties;

    private final HttpClient httpClient;

    public JdkFeishuAlertClient(ObjectMapper objectMapper, XxlJobAlertProperties properties) {
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.getFeishu().getTimeout())
                .build();
    }

    @Override
    public void sendCard(FeishuCredentials credentials, Map<String, Object> card) {
        String token = tenantAccessToken(credentials);
        Map<String, Object> payload = Map.of(
                "receive_id", credentials.receiveId(),
                "msg_type", "interactive",
                "content", writeJson(card)
        );
        String query = "receive_id_type=" + urlEncode(credentials.receiveIdType());
        Map<?, ?> response = postJson(
                properties.getFeishu().getBaseUrl() + "/im/v1/messages?" + query,
                token,
                payload
        );
        ensureSuccess(response);
    }

    private String tenantAccessToken(FeishuCredentials credentials) {
        Map<?, ?> response = postJson(
                properties.getFeishu().getBaseUrl() + "/auth/v3/tenant_access_token/internal",
                null,
                Map.of("app_id", credentials.appId(), "app_secret", credentials.appSecret())
        );
        ensureSuccess(response);
        Object token = response.get("tenant_access_token");
        if (token == null || String.valueOf(token).isBlank()) {
            throw new IllegalStateException("Feishu response did not include tenant_access_token");
        }
        return String.valueOf(token);
    }

    private Map<?, ?> postJson(String url, String token, Map<String, Object> payload) {
        try {
            HttpRequest.Builder requestBuilder = HttpRequest.newBuilder(URI.create(url))
                    .timeout(properties.getFeishu().getTimeout())
                    .header("Content-Type", "application/json; charset=utf-8")
                    .POST(HttpRequest.BodyPublishers.ofString(writeJson(payload), StandardCharsets.UTF_8));
            if (token != null && !token.isBlank()) {
                requestBuilder.header("Authorization", "Bearer " + token);
            }
            HttpResponse<String> response = httpClient.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("Feishu HTTP " + response.statusCode() + ": " + trim(response.body()));
            }
            return objectMapper.readValue(response.body(), Map.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Feishu request failed: " + exception.getMessage(), exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Feishu request interrupted", exception);
        }
    }

    private void ensureSuccess(Map<?, ?> response) {
        Object code = response.get("code");
        int numericCode = code == null ? 0
                : code instanceof Number number ? number.intValue() : Integer.parseInt(String.valueOf(code));
        if (numericCode != 0) {
            Object message = response.containsKey("msg") ? response.get("msg") : "unknown";
            throw new IllegalStateException(
                    "Feishu API error code=" + numericCode + " msg=" + message
            );
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("JSON serialize failed: " + exception.getMessage(), exception);
        }
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value == null ? "chat_id" : value, StandardCharsets.UTF_8);
    }

    private String trim(String value) {
        if (value == null || value.length() <= 500) {
            return value;
        }
        return value.substring(0, 500);
    }
}
