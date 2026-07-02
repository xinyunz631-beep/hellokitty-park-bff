package com.example.hellokitty.thirdparty.client.chuanglan;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.thirdparty.config.chuanglan.ChuanglanSmsProperties;
import com.example.hellokitty.thirdparty.dto.chuanglan.ChuanglanSmsSendResponse;
import com.example.hellokitty.thirdparty.dto.chuanglan.ChuanglanTicketIssueFailedSmsRequest;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRecord;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * 创蓝国内短信模板发送客户端。
 */
@Service
public class ChuanglanSmsClient {

    private static final Logger log = LoggerFactory.getLogger(ChuanglanSmsClient.class);

    private static final String VENDOR = "CHUANGLAN";

    private static final String TICKET_ISSUE_FAILED_OPERATION = "ticketIssueFailedSms";

    private static final String HMAC_HEADER = "X-QA-Hmac-Signature";

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ChuanglanSmsProperties properties;

    private final ObjectMapper objectMapper;

    private final ThirdPartyApiCallLogRepository callLogRepository;

    private final RestClient restClient;

    public ChuanglanSmsClient(ChuanglanSmsProperties properties,
                              ObjectMapper objectMapper,
                              ThirdPartyApiCallLogRepository callLogRepository) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.callLogRepository = callLogRepository;
        this.restClient = RestClient.builder()
                .requestFactory(requestFactory(properties.getConnectTimeout(), properties.getReadTimeout()))
                .build();
    }

    public ChuanglanSmsSendResponse sendTicketIssueFailed(ChuanglanTicketIssueFailedSmsRequest request) {
        ensureConfigured();
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        Map<String, Object> payload = ticketIssueFailedPayload(request, nonce, timestamp);
        return postTemplateSms(TICKET_ISSUE_FAILED_OPERATION, request.businessOrderNo(), payload, nonce, timestamp);
    }

    Map<String, Object> ticketIssueFailedPayload(ChuanglanTicketIssueFailedSmsRequest request,
                                                 String nonce,
                                                 String timestamp) {
        if (request == null) {
            throw new BizException("CHUANGLAN_SMS_REQUEST_INVALID", "创蓝出票失败短信请求不能为空");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("account", requireText(properties.getAccount(), "创蓝短信 API 账号未配置"));
        payload.put("timestamp", requireText(timestamp, "创蓝短信时间戳不能为空"));
        payload.put("nonce", requireText(nonce, "创蓝短信 nonce 不能为空"));
        payload.put("phoneNumbers", requireText(request.phoneNumber(), "创蓝短信接收手机号不能为空"));
        payload.put("templateId", requireText(properties.getTemplateId(), "创蓝出票失败短信模板 ID 未配置"));
        String templateParamJson = templateParamJson(request.templateParams());
        if (StringUtils.hasText(templateParamJson)) {
            payload.put("templateParamJson", templateParamJson);
        }
        if (StringUtils.hasText(properties.getSignature())) {
            payload.put("signature", properties.getSignature());
        }
        payload.put("report", String.valueOf(properties.isReport()));
        if (StringUtils.hasText(properties.getCallbackUrl())) {
            payload.put("callbackUrl", properties.getCallbackUrl());
        }
        payload.put("uid", requireText(request.businessOrderNo(), "创蓝短信业务订单号不能为空"));
        return payload;
    }

    String signatureHeader(String nonce, String timestamp) {
        String md5Password = md5Lower(requireText(properties.getPassword(), "创蓝短信 API 密码未配置"));
        String[] sourceParts = new String[]{md5Password, requireText(timestamp, "创蓝短信时间戳不能为空"),
                requireText(nonce, "创蓝短信 nonce 不能为空")};
        Arrays.sort(sourceParts);
        return hmacSha256Hex(md5Password, String.join("", sourceParts));
    }

    private ChuanglanSmsSendResponse postTemplateSms(String operation,
                                                     String businessOrderNo,
                                                     Map<String, Object> payload,
                                                     String nonce,
                                                     String timestamp) {
        URI uri = URI.create(requireText(properties.getSendUrl(), "创蓝短信发送地址未配置"));
        String endpointForLog = uri.toString();
        Map<String, Object> sanitizedRequestPayload = sanitizeMap(payload);
        Instant start = Instant.now();
        // 文件日志只记录字段名和脱敏摘要，避免泄露 API 凭证、手机号和完整表单值。
        log.info("thirdparty.chuanglan.http.start path={} formKeys={}", uri.getPath(), payload.keySet());
        try {
            String responseBody = restClient.post()
                    .uri(uri)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HMAC_HEADER, signatureHeader(nonce, timestamp))
                    .body(payload)
                    .retrieve()
                    .body(String.class);
            Map<String, Object> fields = parseJsonObject(responseBody);
            ChuanglanSmsSendResponse response = new ChuanglanSmsSendResponse(fields);
            long elapsedMs = Duration.between(start, Instant.now()).toMillis();
            Map<String, Object> sanitizedResponsePayload = sanitizeMap(fields);
            if (response.submittedSuccess()) {
                callLogRepository.save(new ThirdPartyApiCallLogRecord(
                        VENDOR,
                        operation,
                        endpointForLog,
                        "POST",
                        businessOrderNo,
                        sanitizedRequestPayload,
                        sanitizedResponsePayload,
                        null,
                        "SUCCESS",
                        response.code(),
                        null,
                        null,
                        elapsedMs
                ));
                log.info("thirdparty.chuanglan.http.success path={} elapsedMs={} responseKeys={}",
                        uri.getPath(), elapsedMs, fields.keySet());
                return response;
            }
            callLogRepository.save(new ThirdPartyApiCallLogRecord(
                    VENDOR,
                    operation,
                    endpointForLog,
                    "POST",
                    businessOrderNo,
                    sanitizedRequestPayload,
                    sanitizedResponsePayload,
                    null,
                    "FAILED",
                    response.code(),
                    response.code(),
                    response.errorMsg(),
                    elapsedMs
            ));
            log.warn("thirdparty.chuanglan.http.failed path={} elapsedMs={} code={} responseKeys={}",
                    uri.getPath(), elapsedMs, response.code(), fields.keySet());
            throw new BizException("CHUANGLAN_SMS_SUBMIT_FAILED",
                    "创蓝短信提交失败: " + response.code() + " " + response.errorMsg());
        } catch (BizException exception) {
            if ("CHUANGLAN_SMS_SUBMIT_FAILED".equals(exception.code())) {
                throw exception;
            }
            saveExceptionCallLog(operation, businessOrderNo, endpointForLog, sanitizedRequestPayload, start, exception);
            log.error("thirdparty.chuanglan.http.failed path={} elapsedMs={} error={}",
                    uri.getPath(), Duration.between(start, Instant.now()).toMillis(), exception.getMessage(), exception);
            throw exception;
        } catch (RuntimeException exception) {
            saveExceptionCallLog(operation, businessOrderNo, endpointForLog, sanitizedRequestPayload, start, exception);
            log.error("thirdparty.chuanglan.http.failed path={} elapsedMs={} error={}",
                    uri.getPath(), Duration.between(start, Instant.now()).toMillis(), exception.getMessage(), exception);
            throw exception;
        }
    }

    private void saveExceptionCallLog(String operation,
                                      String businessOrderNo,
                                      String endpointForLog,
                                      Map<String, Object> sanitizedRequestPayload,
                                      Instant start,
                                      RuntimeException exception) {
        long elapsedMs = Duration.between(start, Instant.now()).toMillis();
        callLogRepository.save(new ThirdPartyApiCallLogRecord(
                VENDOR,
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
    }

    private String templateParamJson(Map<String, String> params) {
        if (params == null || params.isEmpty()) {
            return "";
        }
        Map<String, String> orderedParams = new LinkedHashMap<>();
        new TreeMap<>(params).forEach((key, value) -> {
            if (StringUtils.hasText(key) && value != null) {
                orderedParams.put(key, value);
            }
        });
        if (orderedParams.isEmpty()) {
            return "";
        }
        List<Map<String, String>> groups = new ArrayList<>();
        groups.add(orderedParams);
        try {
            return objectMapper.writeValueAsString(groups);
        } catch (JacksonException exception) {
            throw new BizException("CHUANGLAN_SMS_REQUEST_INVALID", "创蓝短信模板参数 JSON 生成失败");
        }
    }

    private Map<String, Object> parseJsonObject(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            throw new BizException("CHUANGLAN_SMS_EMPTY_RESPONSE", "创蓝短信接口返回为空");
        }
        try {
            return new LinkedHashMap<>(objectMapper.readValue(responseBody, MAP_TYPE));
        } catch (JacksonException exception) {
            throw new BizException("CHUANGLAN_SMS_RESPONSE_INVALID", "创蓝短信接口返回格式不正确");
        }
    }

    private Map<String, Object> sanitizeMap(Map<String, Object> fields) {
        Map<String, Object> payload = new LinkedHashMap<>();
        fields.forEach((key, value) -> payload.put(key, sensitiveKey(key) ? "***" : value));
        return payload;
    }

    private static boolean sensitiveKey(String key) {
        String normalizedKey = key == null ? "" : key.toLowerCase();
        return normalizedKey.contains("account")
                || normalizedKey.contains("password")
                || normalizedKey.contains("phone")
                || normalizedKey.contains("mobile")
                || normalizedKey.contains("tel")
                || normalizedKey.contains("sign")
                || normalizedKey.contains("callback")
                || normalizedKey.contains("templateparamjson");
    }

    private void ensureConfigured() {
        if (!properties.isEnabled()) {
            throw new BizException("CHUANGLAN_SMS_DISABLED", "创蓝短信接口未启用");
        }
        requireText(properties.getSendUrl(), "创蓝短信发送地址未配置");
        requireText(properties.getAccount(), "创蓝短信 API 账号未配置");
        requireText(properties.getPassword(), "创蓝短信 API 密码未配置");
        requireText(properties.getTemplateId(), "创蓝出票失败短信模板 ID 未配置");
    }

    private SimpleClientHttpRequestFactory requestFactory(Duration connectTimeout, Duration readTimeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(connectTimeout == null ? Duration.ofSeconds(3) : connectTimeout);
        requestFactory.setReadTimeout(readTimeout == null ? Duration.ofSeconds(10) : readTimeout);
        return requestFactory;
    }

    private static String md5Lower(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(digest.digest(content.getBytes(StandardCharsets.UTF_8))).toLowerCase();
        } catch (NoSuchAlgorithmException exception) {
            throw new BizException("CHUANGLAN_SMS_SIGN_FAILED", "生成创蓝短信 MD5 摘要失败");
        }
    }

    private static String hmacSha256Hex(String key, String content) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(content.getBytes(StandardCharsets.UTF_8))).toLowerCase();
        } catch (Exception exception) {
            throw new BizException("CHUANGLAN_SMS_SIGN_FAILED", "生成创蓝短信 HMAC 签名失败");
        }
    }

    private static String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("CHUANGLAN_SMS_REQUEST_INVALID", message);
        }
        return value;
    }
}
