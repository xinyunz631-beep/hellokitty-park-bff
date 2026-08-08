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
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 三方接口异常飞书告警（interactive 卡片，与告警群既有监控/发布通知同款样式）。
 *
 * <p>与 xxl-job 告警同一套机制：应用机器人发群消息，凭证默认读
 * {@code /etc/hellokitty-alerting/feishu.env}（两台 app 主机已预置），
 * 也可由 Nacos/环境变量覆盖，不需要往群里加自定义机器人 webhook。</p>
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

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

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

    private volatile Credentials credentialsCache;

    private volatile boolean credentialsMissingWarned;

    private volatile String tenantToken;

    private volatile long tenantTokenExpireAtMs;

    public FeishuAlertNotifier(FeishuAlertProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getRequestTimeout());
        requestFactory.setReadTimeout(properties.getRequestTimeout());
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    /**
     * 厂商 HTTP 调用抛异常时告警（红卡）。只带脱敏摘要，异常消息截断，
     * 不携带账号、token、签名、手机号等敏感字段。
     */
    public void vendorCallFailed(String vendor, String operation, String endpoint,
                                 String businessOrderNo, RuntimeException exception, long elapsedMs) {
        try {
            if (!ready()) {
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
            if (!ready()) {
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

    /** 开关 + 凭证齐备才算可用；凭证缺失只 warn 一次。 */
    private boolean ready() {
        if (!properties.isEnabled()) {
            return false;
        }
        if (credentials() != null) {
            return true;
        }
        if (!credentialsMissingWarned) {
            credentialsMissingWarned = true;
            log.warn("thirdparty.alert.feishu.disabled 缺少飞书凭证（{} 或 FEISHU_APP_ID/FEISHU_APP_SECRET/FEISHU_CHAT_ID）",
                    properties.getConfigFile());
        }
        return false;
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
        Map<String, Object> cardWrapper = new LinkedHashMap<>();
        cardWrapper.put("msg_type", "interactive");
        cardWrapper.put("card", card);
        try {
            return objectMapper.writeValueAsString(cardWrapper);
        } catch (Exception exception) {
            throw new IllegalStateException("飞书告警卡片序列化失败", exception);
        }
    }

    /** 通过飞书应用机器人把 interactive 卡片发到群；content 必须是卡片 JSON 字符串。 */
    void sendSafely(String cardJson) {
        try {
            Credentials credentials = credentials();
            if (credentials == null) {
                return;
            }
            String token = tenantToken();
            if (token == null) {
                return;
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("receive_id", credentials.receiveId());
            body.put("msg_type", "interactive");
            body.put("content", cardJson);
            String response = restClient.post()
                    .uri(properties.getBaseUrl() + "/im/v1/messages?receive_id_type=" + credentials.receiveIdType())
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + token)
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

    /** tenant_access_token 缓存到过期前 5 分钟再刷新。 */
    private String tenantToken() {
        String token = tenantToken;
        if (token != null && nowMillis() < tenantTokenExpireAtMs) {
            return token;
        }
        synchronized (this) {
            if (tenantToken != null && nowMillis() < tenantTokenExpireAtMs) {
                return tenantToken;
            }
            Credentials credentials = credentials();
            if (credentials == null) {
                return null;
            }
            try {
                String response = restClient.post()
                        .uri(properties.getBaseUrl() + "/auth/v3/tenant_access_token/internal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(objectMapper.writeValueAsString(Map.of(
                                "app_id", credentials.appId(),
                                "app_secret", credentials.appSecret())))
                        .retrieve()
                        .body(String.class);
                Map<String, Object> fields = objectMapper.readValue(response, MAP_TYPE);
                Object code = fields.get("code");
                if (code == null || !"0".equals(String.valueOf(code))) {
                    log.warn("thirdparty.alert.feishu.token.unexpected response={}", truncate(response));
                    return null;
                }
                long expireSeconds = fields.get("expire") instanceof Number number ? number.longValue() : 7200L;
                tenantToken = String.valueOf(fields.get("tenant_access_token"));
                tenantTokenExpireAtMs = nowMillis() + (expireSeconds - 300) * 1000L;
                return tenantToken;
            } catch (Exception tokenException) {
                log.warn("thirdparty.alert.feishu.token.failed error={}", tokenException.getMessage());
                return null;
            }
        }
    }

    /** 凭证优先级：Nacos 配置 > 凭证文件 > 环境变量，与 xxl-job 告警一致。 */
    private Credentials credentials() {
        Credentials credentials = credentialsCache;
        if (credentials != null) {
            return credentials;
        }
        synchronized (this) {
            if (credentialsCache != null) {
                return credentialsCache;
            }
            Map<String, String> fileValues = loadFileValues(properties.getConfigFile());
            String appId = firstText(properties.getAppId(),
                    fileValues.get("FEISHU_APP_ID"), System.getenv("FEISHU_APP_ID"));
            String appSecret = firstText(properties.getAppSecret(),
                    fileValues.get("FEISHU_APP_SECRET"), System.getenv("FEISHU_APP_SECRET"));
            String receiveId = firstText(properties.getReceiveId(),
                    fileValues.get("FEISHU_CHAT_ID"), fileValues.get("FEISHU_RECEIVE_ID"),
                    System.getenv("FEISHU_CHAT_ID"), System.getenv("FEISHU_RECEIVE_ID"));
            String receiveIdType = firstText(properties.getReceiveIdType(),
                    fileValues.get("FEISHU_RECEIVE_ID_TYPE"), System.getenv("FEISHU_RECEIVE_ID_TYPE"),
                    "chat_id");
            if (StringUtils.hasText(appId) && StringUtils.hasText(appSecret) && StringUtils.hasText(receiveId)) {
                credentialsCache = new Credentials(appId, appSecret, receiveId, receiveIdType);
            }
            return credentialsCache;
        }
    }

    private static Map<String, String> loadFileValues(String configFile) {
        if (!StringUtils.hasText(configFile)) {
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
                values.put(line.substring(0, index).trim(), stripQuotes(line.substring(index + 1).trim()));
            }
        } catch (IOException exception) {
            log.warn("thirdparty.alert.feishu.config.read.failed path={} error={}",
                    configFile, exception.getMessage());
        }
        return values;
    }

    private static String stripQuotes(String value) {
        if (value.length() >= 2
                && ((value.startsWith("\"") && value.endsWith("\""))
                || (value.startsWith("'") && value.endsWith("'")))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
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

    private record Credentials(String appId, String appSecret, String receiveId, String receiveIdType) {
    }

    private static final class MuteState {
        private long lastSentAtMs;
        private long suppressedCount;
    }
}
