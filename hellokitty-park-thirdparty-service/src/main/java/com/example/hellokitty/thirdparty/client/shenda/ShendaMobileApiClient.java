package com.example.hellokitty.thirdparty.client.shenda;

import com.example.hellokitty.thirdparty.alert.FeishuAlertNotifier;
import com.example.hellokitty.thirdparty.config.shenda.ShendaMobileApiProperties;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaBillUploadRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaMethodCallRequest;
import com.example.hellokitty.thirdparty.dto.shenda.ShendaMobileApiResponse;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRecord;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;

import com.example.hellokitty.common.error.BizException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.Array;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * 深大接口客户端。
 */
@Service
public class ShendaMobileApiClient {

    private static final Logger log = LoggerFactory.getLogger(ShendaMobileApiClient.class);

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private static final DateTimeFormatter SHENDA_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    // 深大 8050/8051 零售单据服务要求传 storageCode，但实际验签原串不包含该字段。
    private static final Set<String> BILL_UPLOAD_UNSIGNED_FIELDS = Set.of("storageCode");

    private final ShendaMobileApiProperties properties;

    private final ObjectMapper objectMapper;

    private final ThirdPartyApiCallLogRepository callLogRepository;

    private final FeishuAlertNotifier alertNotifier;

    private final RestClient restClient;

    public ShendaMobileApiClient(ShendaMobileApiProperties properties,
                                 ObjectMapper objectMapper,
                                 ThirdPartyApiCallLogRepository callLogRepository,
                                 FeishuAlertNotifier alertNotifier) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.callLogRepository = callLogRepository;
        this.alertNotifier = alertNotifier;
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory(properties.getConnectTimeout(), properties.getReadTimeout()))
                .build();
    }

    public ShendaMobileApiResponse callMethod(ShendaMethodCallRequest request) {
        Map<String, Object> payload = methodPayload(request);
        Map<String, Object> fields = postForm(properties.getEndpoints().getMethod(),
                "callMethod", request.methodName(), payload);
        return new ShendaMobileApiResponse(fields);
    }

    public ShendaMobileApiResponse uploadBill(ShendaBillUploadRequest request) {
        Map<String, Object> payload = billUploadPayload(request);
        Map<String, Object> fields = postJson(properties.getEndpoints().getBillUpload(),
                "uploadBill", request.billNo(), payload);
        return new ShendaMobileApiResponse(fields);
    }

    private Map<String, Object> postJson(String path, String operation, String businessOrderNo,
                                         Map<String, Object> payload) {
        return post(path, operation, businessOrderNo, payload, MediaType.APPLICATION_JSON);
    }

    private Map<String, Object> postForm(String path, String operation, String businessOrderNo,
                                         Map<String, Object> payload) {
        return post(path, operation, businessOrderNo, payload, MediaType.APPLICATION_FORM_URLENCODED);
    }

    private Map<String, Object> post(String path, String operation, String businessOrderNo,
                                     Map<String, Object> payload, MediaType contentType) {
        ensureEnabled();
        URI uri = endpoint(path);
        String endpointForLog = uri.toString();
        Instant start = Instant.now();
        // 文件日志只记录字段和值的脱敏摘要，避免泄露账号、token、手机号、证件号和完整业务敏感数据。
        log.info("thirdparty.shenda.http.start endpoint={} jsonKeys={}", endpointForLog, payload.keySet());
        Map<String, Object> sanitizedRequestPayload = sanitizeMap(payload);
        log.info("thirdparty.shenda.http.request endpoint={} requestPayload={}", endpointForLog, sanitizedRequestPayload);
        try {
            String responseBody = restClient.post()
                    .uri(uri)
                    .contentType(contentType)
                    .body(requestBody(payload, contentType))
                    .retrieve()
                    .body(String.class);
            Map<String, Object> fields = parseJsonObject(responseBody);
            long elapsedMs = Duration.between(start, Instant.now()).toMillis();
            Map<String, Object> sanitizedResponsePayload = sanitizeMap(fields);
            callLogRepository.save(new ThirdPartyApiCallLogRecord(
                    "SHENDA",
                    operation,
                    endpointForLog,
                    "POST",
                    businessOrderNo,
                    sanitizedRequestPayload,
                    sanitizedResponsePayload,
                    null,
                    "SUCCESS",
                    firstText(asText(fields.get("errCode")), asText(fields.get("code"))),
                    null,
                    null,
                    elapsedMs
            ));
            log.info("thirdparty.shenda.http.success endpoint={} elapsedMs={} responseKeys={}",
                    endpointForLog, elapsedMs, fields.keySet());
            log.info("thirdparty.shenda.http.response endpoint={} responsePayload={}",
                    endpointForLog, sanitizedResponsePayload);
            // 此前告警过的操作恢复成功时补发恢复卡；未告警过则内部直接跳过。
            alertNotifier.vendorCallRecovered("SHENDA", operation, endpointForLog, businessOrderNo);
            return fields;
        } catch (RuntimeException exception) {
            long elapsedMs = Duration.between(start, Instant.now()).toMillis();
            callLogRepository.save(new ThirdPartyApiCallLogRecord(
                    "SHENDA",
                    operation,
                    endpointForLog,
                    "POST",
                    businessOrderNo,
                    sanitizedRequestPayload,
                    null,
                    null,
                    "FAILED",
                    null,
                    exception.getClass().getSimpleName(),
                    exception.getMessage(),
                    elapsedMs
            ));
            log.error("thirdparty.shenda.http.failed endpoint={} elapsedMs={} error={}",
                    endpointForLog, elapsedMs, exception.getMessage(), exception);
            log.info("thirdparty.shenda.http.failed.payload endpoint={} requestPayload={}",
                    endpointForLog, sanitizedRequestPayload);
            // 飞书告警只带脱敏摘要（操作/单号/异常类型），同类错误按窗口抑制，发送失败不影响主链路。
            alertNotifier.vendorCallFailed("SHENDA", operation, endpointForLog,
                    businessOrderNo, exception, elapsedMs);
            throw exception;
        }
    }

    private Object requestBody(Map<String, Object> payload, MediaType contentType) {
        if (!MediaType.APPLICATION_FORM_URLENCODED.equals(contentType)) {
            return payload;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        payload.forEach((key, value) -> form.add(key, value == null ? "" : String.valueOf(value)));
        return form;
    }

    private Map<String, Object> sanitizeMap(Map<String, Object> fields) {
        Map<String, Object> payload = new LinkedHashMap<>();
        fields.forEach((key, value) -> payload.put(key, sensitiveKey(key) ? "***" : sanitizeValue(value)));
        return payload;
    }

    private Object sanitizeValue(Object value) {
        if (value instanceof Map<?, ?> mapValue) {
            Map<String, Object> sanitized = new LinkedHashMap<>();
            mapValue.forEach((key, nestedValue) -> {
                String textKey = String.valueOf(key);
                sanitized.put(textKey, sensitiveKey(textKey) ? "***" : sanitizeValue(nestedValue));
            });
            return sanitized;
        }
        if (value instanceof Collection<?> collectionValue) {
            List<Object> sanitized = new ArrayList<>();
            collectionValue.forEach(item -> sanitized.add(sanitizeValue(item)));
            return sanitized;
        }
        if (value != null && value.getClass().isArray()) {
            List<Object> sanitized = new ArrayList<>();
            int length = Array.getLength(value);
            for (int i = 0; i < length; i++) {
                sanitized.add(sanitizeValue(Array.get(value, i)));
            }
            return sanitized;
        }
        return value;
    }

    private static boolean sensitiveKey(String key) {
        String normalizedKey = key == null ? "" : key.toLowerCase();
        return normalizedKey.contains("password")
                || normalizedKey.contains("token")
                || normalizedKey.contains("login")
                || normalizedKey.contains("key")
                || normalizedKey.contains("sign")
                || normalizedKey.contains("mobile")
                || normalizedKey.contains("phone")
                || normalizedKey.contains("tel")
                || normalizedKey.contains("certificate")
                || normalizedKey.contains("idcard")
                || normalizedKey.contains("identity")
                || normalizedKey.contains("cardno")
                || normalizedKey.contains("card_no")
                || normalizedKey.contains("linkname")
                || normalizedKey.contains("username")
                || normalizedKey.contains("realname")
                || normalizedKey.contains("customername")
                || normalizedKey.contains("corpcode");
    }

    private Map<String, Object> methodPayload(ShendaMethodCallRequest request) {
        if (request == null) {
            throw new BizException("SHENDA_REQUEST_INVALID", "深大 METHOD 调用请求不能为空");
        }
        Map<String, Object> params = new LinkedHashMap<>();
        if (request.params() != null) {
            request.params().forEach((key, value) -> {
                if (StringUtils.hasText(key) && value != null) {
                    params.put(key, value);
                }
            });
        }
        params.putIfAbsent("v_sTime", SHENDA_TIME_FORMATTER.format(LocalDateTime.now(ZoneId.systemDefault())));
        params.remove("v_sSign");
        params.put("v_sSign", signature(params, "v_sSign"));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("METHOD", requireText(request.methodName(), "深大 METHOD 调用缺少 methodName"));
        payload.putAll(params);
        payload.putIfAbsent("v_sRet", "");
        payload.putIfAbsent("v_sMsg", "");
        payload.put("DATATYPE", StringUtils.hasText(properties.getMethodDataType())
                ? properties.getMethodDataType()
                : "JSON");
        return payload;
    }

    private Map<String, Object> billUploadPayload(ShendaBillUploadRequest request) {
        if (request == null) {
            throw new BizException("SHENDA_REQUEST_INVALID", "深大单据上报请求不能为空");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("timeStamp", requireText(request.timeStamp(), "深大单据上报缺少 timeStamp"));
        payload.put("billNo", requireText(request.billNo(), "深大单据上报缺少 billNo"));
        payload.put("tradeDate", requireText(request.tradeDate(), "深大单据上报缺少 tradeDate"));
        payload.put("locationCode", requireText(request.locationCode(), "深大单据上报缺少 locationCode"));
        payload.put("storageCode", requireText(request.storageCode(), "深大单据上报缺少 storageCode"));
        payload.put("GoodsInfo", requireMaps(request.goodsInfo(), "深大单据上报商品明细不能为空"));
        payload.put("PayInfo", requireMaps(request.payInfo(), "深大单据上报支付信息不能为空"));
        payload.put("Sign", signature(payload, "Sign", BILL_UPLOAD_UNSIGNED_FIELDS));
        return payload;
    }

    private String signature(Map<String, Object> fields, String signField) {
        return signature(fields, signField, Set.of());
    }

    private String signature(Map<String, Object> fields, String signField, Set<String> unsignedFields) {
        String signKey = requireText(properties.getSignKey(), "深大接口签名 key 未配置");
        Map<String, String> signFields = new TreeMap<>();
        fields.forEach((key, value) -> {
            if (!signField.equals(key) && !unsignedFields.contains(key) && signableValue(value)) {
                signFields.put(key, String.valueOf(value));
            }
        });
        StringBuilder source = new StringBuilder();
        signFields.forEach((key, value) -> {
            if (source.length() > 0) {
                source.append('&');
            }
            source.append(key).append('=').append(value);
        });
        if (source.length() > 0) {
            source.append('&');
        }
        source.append("key=").append(signKey);
        return md5Upper(source.toString());
    }

    private static boolean signableValue(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof CharSequence charSequence) {
            return StringUtils.hasText(charSequence.toString());
        }
        if (value instanceof Map<?, ?> || value instanceof Collection<?>) {
            return false;
        }
        return !value.getClass().isArray();
    }

    private static String md5Upper(String source) {
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            byte[] digest = md5.digest(source.getBytes(StandardCharsets.UTF_8));
            char[] chars = new char[digest.length * 2];
            char[] hex = "0123456789ABCDEF".toCharArray();
            for (int i = 0; i < digest.length; i++) {
                int value = digest[i] & 0xFF;
                chars[i * 2] = hex[value >>> 4];
                chars[i * 2 + 1] = hex[value & 0x0F];
            }
            return new String(chars);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("MD5 algorithm unavailable", exception);
        }
    }

    private Map<String, Object> parseJsonObject(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            throw new BizException("SHENDA_EMPTY_RESPONSE", "深大接口返回为空");
        }
        try {
            Map<String, Object> fields = objectMapper.readValue(responseBody, MAP_TYPE);
            return new LinkedHashMap<>(fields);
        } catch (JacksonException exception) {
            throw new BizException("SHENDA_RESPONSE_INVALID", "深大接口返回格式不正确");
        }
    }

    private URI endpoint(String path) {
        String baseUrl = requireText(baseUrlFor(path), "深大接口 base-url 未配置");
        return UriComponentsBuilder.fromUriString(baseUrl)
                .path(requireText(path, "深大接口路径未配置"))
                .build()
                .toUri();
    }

    private String baseUrlFor(String path) {
        if (path.equals(properties.getEndpoints().getMethod())
                && StringUtils.hasText(properties.getBasicDataBaseUrl())) {
            return properties.getBasicDataBaseUrl();
        }
        return properties.getBaseUrl();
    }

    private void ensureEnabled() {
        if (!properties.isEnabled()) {
            throw new BizException("SHENDA_API_DISABLED", "深大接口未启用");
        }
    }

    private SimpleClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout == null ? Duration.ofSeconds(3) : connectTimeout);
        requestFactory.setReadTimeout(readTimeout == null ? Duration.ofSeconds(10) : readTimeout);
        return requestFactory;
    }

    private static String firstText(String first, String second) {
        return StringUtils.hasText(first) ? first : second;
    }

    private static String asText(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("SHENDA_REQUEST_INVALID", message);
        }
        return value;
    }

    private static List<Map<String, Object>> requireMaps(List<Map<String, Object>> lines, String message) {
        if (lines == null || lines.isEmpty()) {
            throw new BizException("SHENDA_REQUEST_INVALID", message);
        }
        return lines;
    }
}
