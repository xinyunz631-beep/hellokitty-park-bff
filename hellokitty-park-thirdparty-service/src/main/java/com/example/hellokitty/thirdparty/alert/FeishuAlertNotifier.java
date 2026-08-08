package com.example.hellokitty.thirdparty.alert;

import com.example.hellokitty.common.tracing.TraceIdConstants;
import com.example.hellokitty.thirdparty.config.alert.FeishuAlertProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 三方接口异常飞书机器人告警。
 *
 * <p>同类错误（厂商+操作+异常类型）在 {@code mute-minutes} 窗口内只发一次，其余计数合并，
 * 避免厂商故障期间（如连接拒绝风暴）刷屏。告警发送走独立单线程异步执行，
 * 任何发送失败只记 warn，绝不影响三方调用主链路。</p>
 */
@Component
public class FeishuAlertNotifier {

    private static final Logger log = LoggerFactory.getLogger(FeishuAlertNotifier.class);

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final int ERROR_TEXT_MAX_LENGTH = 300;

    private final FeishuAlertProperties properties;

    private final ObjectMapper objectMapper;

    private final RestClient restClient;

    private final ExecutorService executor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "feishu-alert-notifier");
        thread.setDaemon(true);
        return thread;
    });

    private final Map<String, MuteState> muteStates = new ConcurrentHashMap<>();

    public FeishuAlertNotifier(FeishuAlertProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeout());
        requestFactory.setReadTimeout(properties.getReadTimeout());
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    /**
     * 厂商 HTTP 调用抛异常时告警。只传脱敏后的摘要信息，异常消息截断，
     * 不携带账号、token、签名、手机号等敏感字段。
     */
    public void vendorCallFailed(String vendor, String operation, String endpoint,
                                 String businessOrderNo, RuntimeException exception, long elapsedMs) {
        try {
            if (!properties.isEnabled() || !StringUtils.hasText(properties.getWebhookUrl())) {
                return;
            }
            String key = vendor + '|' + operation + '|' + exception.getClass().getSimpleName();
            long now = nowMillis();
            MuteState state = muteStates.computeIfAbsent(key, k -> new MuteState());
            long suppressed;
            synchronized (state) {
                if (now - state.lastSentAtMs < properties.getMuteMinutes() * 60_000L) {
                    state.suppressedCount++;
                    return;
                }
                suppressed = state.suppressedCount;
                state.suppressedCount = 0;
                state.lastSentAtMs = now;
            }
            String text = buildText(vendor, operation, endpoint, businessOrderNo, exception, elapsedMs, suppressed);
            executor.execute(() -> sendSafely(text));
        } catch (Exception alertException) {
            log.warn("thirdparty.alert.feishu.suppressed error={}", alertException.getMessage());
        }
    }

    private String buildText(String vendor, String operation, String endpoint,
                             String businessOrderNo, RuntimeException exception, long elapsedMs, long suppressed) {
        StringBuilder text = new StringBuilder(properties.getTitlePrefix()).append('\n');
        text.append("厂商: ").append(vendor).append('\n');
        text.append("操作: ").append(operation).append('\n');
        if (StringUtils.hasText(businessOrderNo)) {
            text.append("单号: ").append(businessOrderNo).append('\n');
        }
        text.append("地址: ").append(endpoint).append('\n');
        text.append("异常: ").append(exception.getClass().getSimpleName()).append(": ")
                .append(truncate(exception.getMessage())).append('\n');
        text.append("耗时: ").append(elapsedMs).append("ms\n");
        String traceId = MDC.get(TraceIdConstants.TRACE_ID_MDC_KEY);
        if (StringUtils.hasText(traceId)) {
            text.append("traceId: ").append(traceId).append('\n');
        }
        text.append("时间: ").append(TIME_FORMATTER.format(LocalDateTime.now()));
        if (suppressed > 0) {
            text.append("\n备注: 同类错误 ").append(properties.getMuteMinutes()).append(" 分钟内已抑制 ")
                    .append(suppressed).append(" 条");
        }
        return text.toString();
    }

    /** 飞书自定义机器人文本消息；机器人开启签名校验时附带 timestamp+sign。 */
    void sendSafely(String text) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            if (StringUtils.hasText(properties.getSecret())) {
                String timestamp = String.valueOf(System.currentTimeMillis() / 1000);
                body.put("timestamp", timestamp);
                body.put("sign", sign(timestamp, properties.getSecret()));
            }
            body.put("msg_type", "text");
            body.put("content", Map.of("text", text));
            String response = restClient.post()
                    .uri(properties.getWebhookUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(body))
                    .retrieve()
                    .body(String.class);
            if (response == null || !response.contains("\"code\":0")) {
                log.warn("thirdparty.alert.feishu.send.unexpected response={}", truncate(response));
            }
        } catch (Exception sendException) {
            log.warn("thirdparty.alert.feishu.send.failed error={}", sendException.getMessage());
        }
    }

    /** 飞书签名算法：以 timestamp + "\n" + secret 为 HmacSHA256 的 key，对空串签名后 Base64。 */
    private static String sign(String timestamp, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec((timestamp + "\n" + secret).getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getEncoder().encodeToString(mac.doFinal(new byte[0]));
        } catch (Exception exception) {
            throw new IllegalStateException("飞书告警签名计算失败", exception);
        }
    }

    private static String truncate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= ERROR_TEXT_MAX_LENGTH ? text : text.substring(0, ERROR_TEXT_MAX_LENGTH) + "...";
    }

    /** 时间源，测试可覆盖。 */
    long nowMillis() {
        return System.currentTimeMillis();
    }

    private static final class MuteState {
        private long lastSentAtMs;
        private long suppressedCount;
    }
}
