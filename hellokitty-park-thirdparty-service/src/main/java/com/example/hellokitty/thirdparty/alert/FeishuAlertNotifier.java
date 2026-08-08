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
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 三方接口异常飞书机器人告警（interactive 卡片，与告警群既有监控/发布通知同款样式）。
 *
 * <p>失败发红卡；同类错误（厂商+操作+异常类型）在 {@code mute-minutes} 窗口内只发一次，
 * 其余计数合并，避免厂商故障期间刷屏。告警过的操作恢复成功时补一张绿卡，便于确认故障闭环。
 * 告警发送走独立单线程异步执行，任何发送失败只记 warn，绝不影响三方调用主链路。</p>
 */
@Component
public class FeishuAlertNotifier {

    private static final Logger log = LoggerFactory.getLogger(FeishuAlertNotifier.class);

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final int ERROR_TEXT_MAX_LENGTH = 300;

    /** 厂商编码 → 卡片展示名。 */
    private static final Map<String, String> VENDOR_DISPLAY_NAMES = Map.of(
            "SHENDA", "深大",
            "ZHIYOUBAO", "智游宝");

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
     * 厂商 HTTP 调用抛异常时告警（红卡）。只带脱敏摘要，异常消息截断，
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
            executor.execute(() -> sendSafely(failureCard(vendor, operation, endpoint,
                    businessOrderNo, exception, elapsedMs, suppressed)));
        } catch (Exception alertException) {
            log.warn("thirdparty.alert.feishu.suppressed error={}", alertException.getMessage());
        }
    }

    /** 厂商 HTTP 调用成功时：若该操作此前告警过，补发一张恢复绿卡（只发一次）。 */
    public void vendorCallRecovered(String vendor, String operation, String endpoint, String businessOrderNo) {
        try {
            if (!properties.isEnabled() || !StringUtils.hasText(properties.getWebhookUrl())) {
                return;
            }
            String keyPrefix = vendor + '|' + operation + '|';
            List<String> recoveredKeys = new ArrayList<>();
            for (Map.Entry<String, MuteState> entry : muteStates.entrySet()) {
                if (entry.getKey().startsWith(keyPrefix) && entry.getValue().lastSentAtMs > 0) {
                    recoveredKeys.add(entry.getKey());
                }
            }
            for (String key : recoveredKeys) {
                if (muteStates.remove(key) != null) {
                    executor.execute(() -> sendSafely(recoveryCard(vendor, operation, endpoint, businessOrderNo)));
                }
            }
        } catch (Exception alertException) {
            log.warn("thirdparty.alert.feishu.recover.suppressed error={}", alertException.getMessage());
        }
    }

    private String failureCard(String vendor, String operation, String endpoint, String businessOrderNo,
                               RuntimeException exception, long elapsedMs, long suppressed) {
        String vendorName = VENDOR_DISPLAY_NAMES.getOrDefault(vendor, vendor);
        List<Object> elements = new ArrayList<>();
        elements.add(shortFields(
                field("环境", properties.getEnvName()),
                field("厂商", vendorName + "（" + vendor + "）")));
        elements.add(shortFields(
                field("操作", operation),
                field("耗时", elapsedMs + "ms")));
        elements.add(shortFields(
                field("单号", StringUtils.hasText(businessOrderNo) ? businessOrderNo : "-"),
                field("时间", TIME_FORMATTER.format(LocalDateTime.now()))));
        elements.add(fullText("**地址**\n" + endpoint));
        elements.add(fullText("**异常**\n" + exception.getClass().getSimpleName()
                + ": " + truncate(exception.getMessage())));
        String traceId = MDC.get(TraceIdConstants.TRACE_ID_MDC_KEY);
        if (StringUtils.hasText(traceId)) {
            elements.add(fullText("**traceId**\n" + traceId));
        }
        String note = suppressed > 0
                ? "同类错误 " + properties.getMuteMinutes() + " 分钟内已抑制 " + suppressed + " 条 · "
                + properties.getTitlePrefix()
                : properties.getTitlePrefix();
        return cardJson("red", vendorName + "接口调用失败 | " + properties.getEnvName(), elements, note);
    }

    private String recoveryCard(String vendor, String operation, String endpoint, String businessOrderNo) {
        String vendorName = VENDOR_DISPLAY_NAMES.getOrDefault(vendor, vendor);
        List<Object> elements = new ArrayList<>();
        elements.add(shortFields(
                field("环境", properties.getEnvName()),
                field("厂商", vendorName + "（" + vendor + "）")));
        elements.add(shortFields(
                field("操作", operation),
                field("时间", TIME_FORMATTER.format(LocalDateTime.now()))));
        if (StringUtils.hasText(businessOrderNo)) {
            elements.add(fullText("**恢复后首笔成功单号**\n" + businessOrderNo));
        }
        elements.add(fullText(vendorName + " " + operation + " 调用已恢复正常：" + endpoint));
        return cardJson("green", vendorName + "接口已恢复 | " + properties.getEnvName(),
                elements, properties.getTitlePrefix());
    }

    private String cardJson(String color, String title, List<Object> elements, String note) {
        Map<String, Object> card = new LinkedHashMap<>();
        card.put("config", Map.of("wide_screen_mode", true));
        card.put("header", Map.of(
                "template", color,
                "title", Map.of("tag", "plain_text", "content", title)));
        List<Object> allElements = new ArrayList<>(elements);
        allElements.add(Map.of("tag", "note",
                "elements", List.of(Map.of("tag", "plain_text", "content", note))));
        card.put("elements", allElements);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("msg_type", "interactive");
        body.put("card", card);
        return objectMapper.writeValueAsString(body);
    }

    private static Map<String, Object> field(String name, String value) {
        return Map.of("is_short", true,
                "text", Map.of("tag", "lark_md", "content", "**" + name + "**\n" + value));
    }

    private static Map<String, Object> shortFields(Map<String, Object> left, Map<String, Object> right) {
        return Map.of("tag", "div", "fields", List.of(left, right));
    }

    private static Map<String, Object> fullText(String markdown) {
        return Map.of("tag", "div", "text", Map.of("tag", "lark_md", "content", markdown));
    }

    /** 飞书自定义机器人消息；机器人开启签名校验时附带 timestamp+sign。 */
    void sendSafely(String jsonBody) {
        try {
            Map<String, Object> body = new LinkedHashMap<>(objectMapper.readValue(jsonBody, Map.class));
            if (StringUtils.hasText(properties.getSecret())) {
                String timestamp = String.valueOf(nowMillis() / 1000);
                body.put("timestamp", timestamp);
                body.put("sign", sign(timestamp, properties.getSecret()));
            }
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

    /** 时间源，测试可覆盖。 */
    long nowMillis() {
        return System.currentTimeMillis();
    }

    private static String truncate(String text) {
        if (text == null) {
            return "";
        }
        return text.length() <= ERROR_TEXT_MAX_LENGTH ? text : text.substring(0, ERROR_TEXT_MAX_LENGTH) + "...";
    }

    private static final class MuteState {
        private long lastSentAtMs;
        private long suppressedCount;
    }
}
