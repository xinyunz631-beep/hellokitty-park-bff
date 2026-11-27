package com.example.hellokitty.thirdparty.client.wechat;

import com.example.hellokitty.common.error.BizException;
import com.example.hellokitty.thirdparty.config.wechat.WechatMiniProgramProperties;
import com.example.hellokitty.thirdparty.config.wechat.WechatMiniProgramProperties.AppCredential;
import com.example.hellokitty.thirdparty.config.wechat.WechatMiniProgramProperties.SubscribeTemplate;
import com.example.hellokitty.thirdparty.dto.wechat.WechatSubscribeMessageRequest;
import com.example.hellokitty.thirdparty.dto.wechat.WechatSubscribeMessageResponse;
import com.example.hellokitty.thirdparty.dto.wechat.WechatSubscribeMessagePreflightRequest;
import com.example.hellokitty.thirdparty.dto.wechat.WechatSubscribeMessagePreflightResponse;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRecord;
import com.example.hellokitty.thirdparty.repository.ThirdPartyApiCallLogRepository;
import com.example.hellokitty.thirdparty.repository.WechatSubscribeMessageIdempotencyRepository;
import com.example.hellokitty.thirdparty.repository.WechatSubscribeMessageQuotaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * 微信小程序订阅消息的 access_token 缓存及发送客户端。
 */
@Service
public class WechatMiniProgramSubscribeMessageClient {

    private static final Logger log = LoggerFactory.getLogger(WechatMiniProgramSubscribeMessageClient.class);

    private static final String VENDOR = "WECHAT";
    private static final int WECHAT_ERRCODE_USER_REFUSE = 43101;
    private static final int WECHAT_ERRCODE_ARGUMENT_INVALID = 47003;
    private static final String NUMERIC_AMOUNT_FALLBACK = "0元";
    private static final Pattern STANDARD_WECHAT_AMOUNT = Pattern.compile("^[￥¥$]?\\d+(\\.\\d+)?元?$");

    private static final MediaType WECHAT_JSON_CONTENT_TYPE =
            MediaType.parseMediaType("application/json;charset=UTF-8");

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final WechatMiniProgramProperties properties;

    private final ObjectMapper objectMapper;

    private final ThirdPartyApiCallLogRepository callLogRepository;

    private final WechatSubscribeMessageIdempotencyRepository idempotencyRepository;

    private final WechatSubscribeMessageQuotaRepository quotaRepository;

    private final Map<String, CachedAccessToken> accessTokens = new ConcurrentHashMap<>();

    private final Object tokenLock = new Object();

    public WechatMiniProgramSubscribeMessageClient(WechatMiniProgramProperties properties,
                                                   ObjectMapper objectMapper,
                                                   ThirdPartyApiCallLogRepository callLogRepository,
                                                   WechatSubscribeMessageIdempotencyRepository idempotencyRepository,
                                                   WechatSubscribeMessageQuotaRepository quotaRepository) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.callLogRepository = callLogRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.quotaRepository = quotaRepository;
    }

    /**
     * 使用服务端 allowlist 模板向一个已授权用户发送订阅消息。
     */
    public WechatSubscribeMessageResponse send(String templateKey, WechatSubscribeMessageRequest request) {
        ensureRequestConfigured();
        WechatSubscribeMessageRequest validRequest = requireRequest(request);
        String normalizedTemplateKey = requireText(templateKey, "微信订阅消息 templateKey 不能为空");
        SubscribeTemplate template = resolveTemplate(normalizedTemplateKey);
        AppCredential credential = resolveApp(validRequest.appId());
        validateData(template, validRequest.data());

        String page = firstText(validRequest.page(), template.getPage());
        String miniprogramState = firstText(validRequest.miniprogramState(), template.getMiniprogramState());
        String lang = firstText(validRequest.lang(), template.getLang());
        validateOptionalValues(page, miniprogramState, lang);

        String requestHash = requestHash(normalizedTemplateKey, template.getTemplateId(), validRequest,
                page, miniprogramState, lang);
        WechatSubscribeMessageIdempotencyRepository.Reservation reservation =
                idempotencyRepository.reserveOrReplay(validRequest.idempotencyKey(), requestHash);
        if (!reservation.isNew()) {
            log.info("thirdparty.wechat.subscribe-message.idempotent-replay templateKey={} appId={}",
                    normalizedTemplateKey, credential.getAppId());
            return reservation.replayResponse();
        }

        String accessToken;
        try {
            accessToken = resolveAccessToken(credential);
        } catch (BizException exception) {
            idempotencyRepository.markFailed(validRequest.idempotencyKey(), exception.code(),
                    "微信订阅消息发送前置校验失败；未重复发送");
            throw exception;
        }

        WechatReply reply;
        try {
            reply = postSubscribeMessage(normalizedTemplateKey, template, validRequest, page,
                    miniprogramState, lang, accessToken);
            if (reply.errcode() == WECHAT_ERRCODE_ARGUMENT_INVALID) {
                WechatSubscribeMessageRequest fallbackRequest = withNumericAmountFallback(validRequest);
                if (fallbackRequest != null) {
                    log.warn("thirdparty.wechat.subscribe-message.http.fallback-amount templateKey={} appId={} errcode={}",
                            normalizedTemplateKey, validRequest.appId(), reply.errcode());
                    reply = postSubscribeMessage(normalizedTemplateKey, template, fallbackRequest, page,
                            miniprogramState, lang, accessToken);
                }
            }
        } catch (BizException exception) {
            if ("WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN".equals(exception.code())) {
                idempotencyRepository.markUnknown(validRequest.idempotencyKey(), exception.code(),
                        "微信发送结果不确定；不得自动重发");
            } else {
                idempotencyRepository.markFailed(validRequest.idempotencyKey(), exception.code(),
                        "微信订阅消息请求未完成");
            }
            throw exception;
        }

        if (reply.errcode() != 0) {
            if (reply.errcode() == WECHAT_ERRCODE_USER_REFUSE) {
                syncQuotaOnRefused(credential.getAppId(), validRequest.openId(), template.getTemplateId(), normalizedTemplateKey);
            }
            String errorCode = "WECHAT_SUBSCRIBE_MESSAGE_SEND_REJECTED";
            String errorMessage = "微信订阅消息发送失败，errcode=" + reply.errcode();
            idempotencyRepository.markFailed(validRequest.idempotencyKey(), errorCode, errorMessage);
            throw new BizException(errorCode, errorMessage);
        }

        syncQuotaOnSent(credential.getAppId(), validRequest.openId(), template.getTemplateId(), normalizedTemplateKey);

        WechatSubscribeMessageResponse response = new WechatSubscribeMessageResponse(
                true,
                reply.errcode(),
                reply.errmsg(),
                reply.msgid(),
                false
        );
        try {
            idempotencyRepository.markSuccess(validRequest.idempotencyKey(), response);
        } catch (RuntimeException exception) {
            // WeChat may already have accepted the message. Keep the idempotency row non-replayable to avoid duplicates.
            try {
                idempotencyRepository.markUnknown(validRequest.idempotencyKey(),
                        "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN", "微信已受理但幂等回执未保存");
            } catch (RuntimeException ignored) {
                log.warn("thirdparty.wechat.subscribe-message.idempotency.persist-failed appId={} templateKey={}",
                        credential.getAppId(), normalizedTemplateKey);
            }
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN",
                    "微信已受理消息，但发送回执未能保存；请核查调用记录后再处理"
            );
        }
        log.info("thirdparty.wechat.subscribe-message.success templateKey={} appId={} msgIdPresent={}",
                normalizedTemplateKey, credential.getAppId(), StringUtils.hasText(reply.msgid()));
        return response;
    }

    /**
     * 校验本地微信 App、模板 allowlist 和字段 schema，并确认服务端可取得 access_token；不发送消息。
     */
    public WechatSubscribeMessagePreflightResponse preflight(
            String templateKey,
            WechatSubscribeMessagePreflightRequest request
    ) {
        ensureRequestConfigured();
        if (request == null) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID", "订阅消息预检请求不能为空");
        }
        String normalizedTemplateKey = requireText(templateKey, "微信订阅消息 templateKey 不能为空");
        requireText(request.appId(), "微信订阅消息 appId 不能为空");
        if (request.data() == null || request.data().isEmpty()) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID", "微信订阅消息 data 不能为空");
        }
        SubscribeTemplate template = resolveTemplate(normalizedTemplateKey);
        AppCredential credential = resolveApp(request.appId());
        validateData(template, request.data());
        validateOptionalValues(template.getPage(), template.getMiniprogramState(), template.getLang());
        // This may call stable_token on a cache miss; the token stays in this service and is never returned or logged.
        resolveAccessToken(credential);
        return new WechatSubscribeMessagePreflightResponse(true, normalizedTemplateKey);
    }

    private WechatReply postSubscribeMessage(String templateKey,
                                              SubscribeTemplate template,
                                              WechatSubscribeMessageRequest request,
                                              String page,
                                              String miniprogramState,
                                              String lang,
                                              String accessToken) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("touser", request.openId());
        payload.put("template_id", template.getTemplateId());
        if (StringUtils.hasText(page)) {
            payload.put("page", page);
        }
        if (StringUtils.hasText(miniprogramState)) {
            payload.put("miniprogram_state", miniprogramState);
        }
        if (StringUtils.hasText(lang)) {
            payload.put("lang", lang);
        }
        payload.put("data", request.data());

        byte[] requestBody;
        try {
            // Jackson emits UTF-8 JSON bytes; supplying the exact byte length avoids chunked transfer encoding.
            requestBody = objectMapper.writeValueAsBytes(payload);
        } catch (JacksonException exception) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID", "微信订阅消息请求序列化失败");
        }

        String endpointForLog = requireText(properties.getSubscribeMessageSendUrl(),
                "微信订阅消息发送地址未配置");
        Map<String, Object> sanitizedRequest = sendRequestLogPayload(
                templateKey, template.getTemplateId(), request, page, miniprogramState, lang);
        Instant start = Instant.now();
        // Log field names and a one-way OpenID digest only; never log OpenID, template values, or access_token.
        log.info("thirdparty.wechat.subscribe-message.http.start templateKey={} appId={} dataFields={}",
                templateKey, request.appId(), request.data().keySet());
        HttpResult httpResult;
        try {
            URI sendUri = UriComponentsBuilder.fromUriString(endpointForLog)
                    .queryParam("access_token", accessToken)
                    .build()
                    .encode()
                    .toUri();
            httpResult = restClient().post()
                    .uri(sendUri)
                    .headers(headers -> {
                        headers.setContentType(WECHAT_JSON_CONTENT_TYPE);
                        headers.setContentLength(requestBody.length);
                    })
                    .body(requestBody)
                    .exchange((outboundRequest, response) -> new HttpResult(
                            response.getStatusCode().value(),
                            response.getBody() == null ? "" : new String(
                                    response.getBody().readAllBytes(), StandardCharsets.UTF_8),
                            requestTransportSummary(outboundRequest.getHeaders(), requestBody.length),
                            responseTransportSummary(response.getHeaders(), response.getStatusCode().value())
                    ));
        } catch (RuntimeException exception) {
            saveSendCallLog(templateKey, endpointForLog,
                    withTransportSummary(sanitizedRequest, plannedRequestTransportSummary(requestBody.length)),
                    noHttpResponseTransportSummary(), "FAILED",
                    null, "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN", "transport_error", start);
            log.warn("thirdparty.wechat.subscribe-message.http.unknown templateKey={} appId={} requestContentLength={} requestTransferEncoding={} errorType={}",
                    templateKey, request.appId(), requestBody.length, "absent", exception.getClass().getSimpleName());
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN",
                    "微信订阅消息请求未收到可靠回执；请核查调用记录后再处理"
            );
        }

        Map<String, Object> responseFields;
        try {
            responseFields = parseJsonObject(httpResult.body());
        } catch (BizException exception) {
            saveSendCallLog(templateKey, endpointForLog,
                    withTransportSummary(sanitizedRequest, httpResult.requestTransportSummary()),
                    httpResult.responseTransportSummary(), "FAILED", null,
                    "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN", "response_invalid", start);
            log.warn("thirdparty.wechat.subscribe-message.http.unknown templateKey={} appId={} requestContentLength={} requestTransferEncoding={} httpStatus={} responseContentType={}",
                    templateKey, request.appId(), httpResult.requestTransportSummary().get("contentLength"),
                    httpResult.requestTransportSummary().get("transferEncoding"), httpResult.statusCode(),
                    httpResult.responseTransportSummary().get("contentType"));
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN",
                    "微信订阅消息响应格式异常；请核查调用记录后再处理"
            );
        }

        Integer errcode = integerValue(responseFields.get("errcode"));
        Map<String, Object> safeResponseSummary = new LinkedHashMap<>(httpResult.responseTransportSummary());
        safeResponseSummary.putAll(responseSummary(responseFields, httpResult.statusCode()));
        if (errcode == null) {
            saveSendCallLog(templateKey, endpointForLog,
                    withTransportSummary(sanitizedRequest, httpResult.requestTransportSummary()),
                    safeResponseSummary, "FAILED", null,
                    "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN", "errcode_missing", start);
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN",
                    "微信订阅消息响应缺少 errcode；请核查调用记录后再处理"
            );
        }

        String errmsg = textValue(responseFields.get("errmsg"));
        String msgid = textValue(responseFields.get("msgid"));
        if (httpResult.statusCode() < 200 || httpResult.statusCode() >= 300) {
            saveSendCallLog(templateKey, endpointForLog,
                    withTransportSummary(sanitizedRequest, httpResult.requestTransportSummary()), safeResponseSummary,
                    "FAILED", String.valueOf(errcode), "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN",
                    "http_status_not_success", start);
            throw new BizException(
                    "WECHAT_SUBSCRIBE_MESSAGE_RESULT_UNKNOWN",
                    "微信订阅消息 HTTP 状态异常；请核查调用记录后再处理"
            );
        }

        if (errcode == 0) {
            saveSendCallLog(templateKey, endpointForLog,
                    withTransportSummary(sanitizedRequest, httpResult.requestTransportSummary()), safeResponseSummary,
                    "SUCCESS", String.valueOf(errcode), null, null, start);
            log.info("thirdparty.wechat.subscribe-message.http.success templateKey={} appId={} msgIdPresent={} elapsedMs={}",
                    templateKey, request.appId(), StringUtils.hasText(msgid),
                    Duration.between(start, Instant.now()).toMillis());
        } else {
            saveSendCallLog(templateKey, endpointForLog,
                    withTransportSummary(sanitizedRequest, httpResult.requestTransportSummary()), safeResponseSummary,
                    "FAILED", String.valueOf(errcode), "WECHAT_SUBSCRIBE_MESSAGE_SEND_REJECTED",
                    "wechat_rejected", start);
            log.warn("thirdparty.wechat.subscribe-message.http.rejected templateKey={} appId={} errcode={} errmsg={} elapsedMs={}",
                    templateKey, request.appId(), errcode, safeErrmsg(errmsg), Duration.between(start, Instant.now()).toMillis());
        }
        return new WechatReply(errcode, errmsg, msgid);
    }

    private String resolveAccessToken(AppCredential credential) {
        CachedAccessToken cached = accessTokens.get(credential.getAppId());
        if (cached != null && cached.expiresAt().isAfter(Instant.now())) {
            return cached.token();
        }
        synchronized (tokenLock) {
            cached = accessTokens.get(credential.getAppId());
            if (cached != null && cached.expiresAt().isAfter(Instant.now())) {
                return cached.token();
            }
            return requestAccessToken(credential);
        }
    }

    private String requestAccessToken(AppCredential credential) {
        String endpoint = requireText(properties.getStableTokenUrl(), "微信 stable_token 地址未配置");
        Map<String, Object> payload = Map.of(
                "grant_type", "client_credential",
                "appid", credential.getAppId(),
                "secret", credential.getAppSecret(),
                "force_refresh", false
        );
        byte[] requestBody;
        try {
            // Jackson emits UTF-8 JSON bytes; supplying the exact byte length avoids chunked transfer encoding.
            requestBody = objectMapper.writeValueAsBytes(payload);
        } catch (JacksonException exception) {
            throw new BizException("WECHAT_ACCESS_TOKEN_FAILED", "微信 access_token 请求序列化失败");
        }
        Instant start = Instant.now();
        // The request body contains AppSecret and the response contains access_token; only the summary is persisted.
        log.info("thirdparty.wechat.stable-token.http.start appId={}", credential.getAppId());
        HttpResult httpResult;
        try {
            httpResult = restClient().post()
                    .uri(URI.create(endpoint))
                    .headers(headers -> {
                        headers.setContentType(WECHAT_JSON_CONTENT_TYPE);
                        headers.setContentLength(requestBody.length);
                    })
                    .body(requestBody)
                    .exchange((outboundRequest, response) -> new HttpResult(
                            response.getStatusCode().value(),
                            response.getBody() == null ? "" : new String(
                                    response.getBody().readAllBytes(), StandardCharsets.UTF_8),
                            requestTransportSummary(outboundRequest.getHeaders(), requestBody.length),
                            responseTransportSummary(response.getHeaders(), response.getStatusCode().value())
                    ));
        } catch (RuntimeException exception) {
            saveTokenCallLog(endpoint, credential.getAppId(), plannedRequestTransportSummary(requestBody.length),
                    noHttpResponseTransportSummary(), "FAILED", null,
                    exception.getClass().getSimpleName(), start);
            log.warn("thirdparty.wechat.stable-token.http.failed appId={} requestContentLength={} requestTransferEncoding={} errorType={}",
                    credential.getAppId(), requestBody.length, "absent", exception.getClass().getSimpleName());
            throw new BizException("WECHAT_ACCESS_TOKEN_FAILED", "微信 access_token 获取失败");
        }

        Map<String, Object> responseFields;
        try {
            responseFields = parseJsonObject(httpResult.body());
        } catch (BizException exception) {
            saveTokenCallLog(endpoint, credential.getAppId(), httpResult.requestTransportSummary(),
                    httpResult.responseTransportSummary(), "FAILED", null,
                    "response_invalid", start);
            log.warn("thirdparty.wechat.stable-token.http.response-invalid appId={} requestContentLength={} requestTransferEncoding={} httpStatus={} responseContentType={}",
                    credential.getAppId(), httpResult.requestTransportSummary().get("contentLength"),
                    httpResult.requestTransportSummary().get("transferEncoding"), httpResult.statusCode(),
                    httpResult.responseTransportSummary().get("contentType"));
            throw new BizException("WECHAT_ACCESS_TOKEN_FAILED", "微信 access_token 响应格式异常");
        }
        Integer errcode = integerValue(responseFields.get("errcode"));
        String token = textValue(responseFields.get("access_token"));
        Long expiresIn = longValue(responseFields.get("expires_in"));
        Map<String, Object> summary = new LinkedHashMap<>(httpResult.responseTransportSummary());
        summary.putAll(tokenResponseSummary(responseFields, httpResult.statusCode()));
        if (httpResult.statusCode() < 200 || httpResult.statusCode() >= 300
                || errcode != null && errcode != 0
                || !StringUtils.hasText(token)) {
            String vendorCode = errcode == null ? null : String.valueOf(errcode);
            saveTokenCallLog(endpoint, credential.getAppId(), httpResult.requestTransportSummary(), summary, "FAILED", vendorCode,
                    "token_response_rejected", start);
            log.warn("thirdparty.wechat.stable-token.http.failed appId={} errcode={} httpStatus={} requestContentLength={} requestTransferEncoding={} responseContentType={}",
                    credential.getAppId(), errcode, httpResult.statusCode(),
                    httpResult.requestTransportSummary().get("contentLength"),
                    httpResult.requestTransportSummary().get("transferEncoding"),
                    httpResult.responseTransportSummary().get("contentType"));
            throw new BizException("WECHAT_ACCESS_TOKEN_FAILED", "微信 access_token 获取失败");
        }

        long remainingSeconds = Math.max(60L, (expiresIn == null ? 7200L : expiresIn)
                - properties.getTokenRefreshMargin().toSeconds());
        accessTokens.put(credential.getAppId(),
                new CachedAccessToken(token, Instant.now().plusSeconds(remainingSeconds)));
        saveTokenCallLog(endpoint, credential.getAppId(), httpResult.requestTransportSummary(), summary, "SUCCESS", "0", null, start);
        log.info("thirdparty.wechat.stable-token.http.success appId={} expiresInSeconds={} elapsedMs={}",
                credential.getAppId(), remainingSeconds, Duration.between(start, Instant.now()).toMillis());
        return token;
    }

    private RestClient restClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(properties.getConnectTimeout());
        requestFactory.setReadTimeout(properties.getReadTimeout());
        return RestClient.builder().requestFactory(requestFactory).build();
    }

    private void ensureRequestConfigured() {
        if (!properties.isEnabled()) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_DISABLED", "微信订阅消息发送未启用");
        }
        requireText(properties.getStableTokenUrl(), "微信 stable_token 地址未配置");
        requireText(properties.getSubscribeMessageSendUrl(), "微信订阅消息发送地址未配置");
        requirePositive(properties.getConnectTimeout(), "微信连接超时未配置");
        requirePositive(properties.getReadTimeout(), "微信读取超时未配置");
        Duration refreshMargin = properties.getTokenRefreshMargin();
        if (refreshMargin == null || refreshMargin.isNegative()) {
            throw new BizException("WECHAT_MINIPROGRAM_CONFIG_INVALID", "微信 access_token 刷新提前量未配置");
        }
    }

    private SubscribeTemplate resolveTemplate(String templateKey) {
        SubscribeTemplate template = properties.getTemplates().get(templateKey);
        if (template == null || !StringUtils.hasText(template.getTemplateId())) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_TEMPLATE_NOT_CONFIGURED",
                    "微信订阅消息模板未配置: " + templateKey);
        }
        return template;
    }

    private AppCredential resolveApp(String appId) {
        for (AppCredential credential : properties.getApps()) {
            if (credential != null && appId.equals(credential.getAppId())
                    && StringUtils.hasText(credential.getAppSecret())) {
                return credential;
            }
        }
        throw new BizException("WECHAT_MINIPROGRAM_APP_NOT_CONFIGURED", "微信小程序 AppID 未配置");
    }

    private void validateData(SubscribeTemplate template, Map<String, Map<String, String>> data) {
        if (template.getAllowedDataFields() == null || template.getAllowedDataFields().isEmpty()) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_TEMPLATE_FIELDS_UNCONFIGURED",
                    "微信订阅消息模板字段 allowlist 未配置");
        }
        Set<String> allowedFields = Set.copyOf(template.getAllowedDataFields());
        List<String> unknownFields = data.keySet().stream()
                .filter(field -> !allowedFields.contains(field))
                .sorted()
                .toList();
        if (!unknownFields.isEmpty()) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_TEMPLATE_FIELD_INVALID",
                    "微信订阅消息包含未配置模板字段");
        }
        List<String> missingFields = template.getRequiredDataFields() == null
                ? List.of()
                : template.getRequiredDataFields().stream().filter(field -> !data.containsKey(field)).sorted().toList();
        if (!missingFields.isEmpty()) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_TEMPLATE_FIELD_MISSING",
                    "微信订阅消息缺少必填模板字段");
        }
        for (Map.Entry<String, Map<String, String>> entry : data.entrySet()) {
            Map<String, String> field = entry.getValue();
            if (field == null || !StringUtils.hasText(field.get("value"))) {
                throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_TEMPLATE_FIELD_INVALID",
                        "微信订阅消息模板字段值不能为空");
            }
            if (field.keySet().stream().anyMatch(key -> !"value".equals(key) && !"color".equals(key))) {
                throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_TEMPLATE_FIELD_INVALID",
                        "微信订阅消息模板字段包含不支持的属性");
            }
        }
    }

    private void validateOptionalValues(String page, String miniprogramState, String lang) {
        if (StringUtils.hasText(page)
                && (page.length() > 512 || page.contains("://") || page.startsWith("/"))) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID",
                    "微信订阅消息 page 必须是小程序内相对路径");
        }
        if (StringUtils.hasText(miniprogramState)
                && !List.of("developer", "trial", "formal").contains(miniprogramState)) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID",
                    "微信订阅消息小程序环境不合法");
        }
        if (StringUtils.hasText(lang)
                && !List.of("zh_CN", "zh_TW", "en").contains(lang)) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID",
                    "微信订阅消息语言不合法");
        }
    }

    private WechatSubscribeMessageRequest requireRequest(WechatSubscribeMessageRequest request) {
        if (request == null) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID", "微信订阅消息请求不能为空");
        }
        requireText(request.appId(), "微信订阅消息 appId 不能为空");
        requireText(request.openId(), "微信订阅消息 openId 不能为空");
        requireText(request.idempotencyKey(), "微信订阅消息 idempotencyKey 不能为空");
        if (request.idempotencyKey().length() > 160) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID", "微信订阅消息 idempotencyKey 过长");
        }
        if (request.data() == null || request.data().isEmpty()) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID", "微信订阅消息 data 不能为空");
        }
        return request;
    }

    private String requestHash(String templateKey,
                               String templateId,
                               WechatSubscribeMessageRequest request,
                               String page,
                               String miniprogramState,
                               String lang) {
        Map<String, Object> canonical = new TreeMap<>();
        canonical.put("templateKey", templateKey);
        canonical.put("templateId", templateId);
        canonical.put("appId", request.appId());
        canonical.put("openId", request.openId());
        canonical.put("page", page == null ? "" : page);
        canonical.put("miniprogramState", miniprogramState == null ? "" : miniprogramState);
        canonical.put("lang", lang == null ? "" : lang);
        Map<String, Object> canonicalData = new TreeMap<>();
        request.data().forEach((fieldName, fieldValues) -> canonicalData.put(
                fieldName,
                fieldValues == null ? Map.of() : new TreeMap<>(fieldValues)
        ));
        canonical.put("data", canonicalData);
        try {
            byte[] bytes = objectMapper.writeValueAsBytes(canonical);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (JacksonException | NoSuchAlgorithmException exception) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID",
                    "微信订阅消息幂等指纹计算失败");
        }
    }

    private Map<String, Object> sendRequestLogPayload(String templateKey,
                                                     String templateId,
                                                     WechatSubscribeMessageRequest request,
                                                     String page,
                                                     String miniprogramState,
                                                     String lang) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("templateKey", templateKey);
        payload.put("templateId", templateId);
        payload.put("appId", request.appId());
        payload.put("openIdHash", sha256Prefix(request.openId()));
        payload.put("dataFields", new ArrayList<>(request.data().keySet()));
        payload.put("pageProvided", StringUtils.hasText(page));
        payload.put("miniprogramState", miniprogramState);
        payload.put("lang", lang);
        payload.put("idempotencyKeyHash", sha256Prefix(request.idempotencyKey()));
        return payload;
    }

    private Map<String, Object> responseSummary(Map<String, Object> responseFields, int httpStatus) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("httpStatus", httpStatus);
        if (responseFields.containsKey("errcode")) {
            result.put("errcode", responseFields.get("errcode"));
        }
        String errmsg = safeErrmsg(textValue(responseFields.get("errmsg")));
        if (StringUtils.hasText(errmsg)) {
            result.put("errmsg", errmsg);
        }
        if (responseFields.containsKey("msgid")) {
            result.put("msgid", responseFields.get("msgid"));
        }
        return result;
    }

    static WechatSubscribeMessageRequest withNumericAmountFallback(WechatSubscribeMessageRequest request) {
        if (request == null || request.data() == null || request.data().isEmpty()) {
            return null;
        }
        boolean changed = false;
        Map<String, Map<String, String>> fallbackData = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, String>> entry : request.data().entrySet()) {
            String fieldName = entry.getKey();
            Map<String, String> fieldValue = entry.getValue();
            if (fieldName != null && fieldName.startsWith("amount") && fieldValue != null) {
                String current = fieldValue.get("value");
                if (StringUtils.hasText(current) && !STANDARD_WECHAT_AMOUNT.matcher(current.trim()).matches()) {
                    Map<String, String> replaced = new LinkedHashMap<>(fieldValue);
                    replaced.put("value", NUMERIC_AMOUNT_FALLBACK);
                    fallbackData.put(fieldName, replaced);
                    changed = true;
                    continue;
                }
            }
            fallbackData.put(fieldName, fieldValue);
        }
        if (!changed) {
            return null;
        }
        return new WechatSubscribeMessageRequest(
                request.appId(),
                request.openId(),
                fallbackData,
                request.page(),
                request.miniprogramState(),
                request.lang(),
                request.idempotencyKey()
        );
    }

    private static String safeErrmsg(String errmsg) {
        if (!StringUtils.hasText(errmsg)) {
            return "";
        }
        String cleaned = errmsg.replace('\r', ' ').replace('\n', ' ').trim();
        return cleaned.length() <= 256 ? cleaned : cleaned.substring(0, 256);
    }

    private static Map<String, Object> withTransportSummary(
            Map<String, Object> requestSummary,
            Map<String, Object> transportSummary
    ) {
        Map<String, Object> result = new LinkedHashMap<>(requestSummary);
        if (transportSummary != null) {
            result.putAll(transportSummary);
        }
        return result;
    }

    private Map<String, Object> tokenResponseSummary(Map<String, Object> responseFields, int httpStatus) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("httpStatus", httpStatus);
        if (responseFields.containsKey("errcode")) {
            result.put("errcode", responseFields.get("errcode"));
        }
        if (responseFields.containsKey("expires_in")) {
            result.put("expires_in", responseFields.get("expires_in"));
        }
        return result;
    }

    private static Map<String, Object> requestTransportSummary(HttpHeaders headers, int bodyLength) {
        Map<String, Object> summary = new LinkedHashMap<>();
        long headerLength = headers.getContentLength();
        summary.put("contentLength", headerLength >= 0 ? headerLength : bodyLength);
        summary.put("transferEncoding", absentAsText(headers.getFirst(HttpHeaders.TRANSFER_ENCODING)));
        summary.put("contentType", absentAsText(headers.getFirst(HttpHeaders.CONTENT_TYPE)));
        return summary;
    }

    private static Map<String, Object> plannedRequestTransportSummary(int bodyLength) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("contentLength", bodyLength);
        summary.put("transferEncoding", "absent");
        summary.put("contentType", WECHAT_JSON_CONTENT_TYPE.toString());
        return summary;
    }

    private static Map<String, Object> responseTransportSummary(HttpHeaders headers, int httpStatus) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("httpStatus", httpStatus);
        summary.put("contentType", absentAsText(headers.getFirst(HttpHeaders.CONTENT_TYPE)));
        return summary;
    }

    private static Map<String, Object> noHttpResponseTransportSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("httpStatus", -1);
        summary.put("contentType", "absent");
        return summary;
    }

    private static String absentAsText(String value) {
        return StringUtils.hasText(value) ? value : "absent";
    }

    private void saveTokenCallLog(String endpoint,
                                  String appId,
                                  Map<String, Object> requestTransportSummary,
                                  Map<String, Object> responsePayload,
                                  String status,
                                  String vendorCode,
                                  String errorCode,
                                  Instant start) {
        Map<String, Object> requestPayload = new LinkedHashMap<>();
        requestPayload.put("appId", appId);
        requestPayload.put("secretProvided", true);
        if (requestTransportSummary != null) {
            requestPayload.putAll(requestTransportSummary);
        }
        saveCallLog("miniProgramStableToken", new ThirdPartyApiCallLogRecord(
                VENDOR,
                "miniProgramStableToken",
                endpoint,
                "POST",
                null,
                requestPayload,
                responsePayload,
                null,
                status,
                vendorCode,
                errorCode,
                errorCode,
                Duration.between(start, Instant.now()).toMillis()
        ));
    }

    private void saveSendCallLog(String templateKey,
                                 String endpoint,
                                 Map<String, Object> requestPayload,
                                 Map<String, Object> responsePayload,
                                 String status,
                                 String vendorCode,
                                 String errorCode,
                                 String errorMessage,
                                 Instant start) {
        saveCallLog("miniProgramSubscribeMessage", new ThirdPartyApiCallLogRecord(
                VENDOR,
                "miniProgramSubscribeMessage",
                endpoint,
                "POST",
                null,
                requestPayload,
                responsePayload,
                null,
                status,
                vendorCode,
                errorCode,
                errorMessage,
                Duration.between(start, Instant.now()).toMillis()
        ));
    }

    private void syncQuotaOnSent(String appId, String openId, String templateId, String templateKey) {
        try {
            quotaRepository.consumeOne(appId, openId, templateId);
        } catch (RuntimeException exception) {
            log.warn("thirdparty.wechat.subscribe-message.quota.consume-failed appId={} templateKey={} errorType={}",
                    appId, templateKey, exception.getClass().getSimpleName());
        }
    }

    private void syncQuotaOnRefused(String appId, String openId, String templateId, String templateKey) {
        try {
            quotaRepository.clearRemaining(appId, openId, templateId);
        } catch (RuntimeException exception) {
            log.warn("thirdparty.wechat.subscribe-message.quota.clear-failed appId={} templateKey={} errorType={}",
                    appId, templateKey, exception.getClass().getSimpleName());
        }
    }

    private void saveCallLog(String operation, ThirdPartyApiCallLogRecord record) {
        try {
            callLogRepository.save(record);
        } catch (RuntimeException exception) {
            // Persistence is best-effort; a call-log outage must not change the WeChat result.
            log.warn("thirdparty.wechat.api.call.log.persist.failed operation={} errorType={}",
                    operation, exception.getClass().getSimpleName());
        }
    }

    private Map<String, Object> parseJsonObject(String body) {
        if (!StringUtils.hasText(body)) {
            throw new BizException("WECHAT_RESPONSE_INVALID", "微信接口返回为空");
        }
        try {
            return new LinkedHashMap<>(objectMapper.readValue(body, MAP_TYPE));
        } catch (JacksonException exception) {
            throw new BizException("WECHAT_RESPONSE_INVALID", "微信接口返回格式异常");
        }
    }

    private static Integer integerValue(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static Long longValue(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String textValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String firstText(String first, String second) {
        return StringUtils.hasText(first) ? first : second;
    }

    private static String requireText(String value, String message) {
        if (!StringUtils.hasText(value)) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_CONFIG_INVALID", message);
        }
        return value;
    }

    private static void requirePositive(Duration value, String message) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_CONFIG_INVALID", message);
        }
    }

    private static String sha256Prefix(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 16);
        } catch (NoSuchAlgorithmException exception) {
            throw new BizException("WECHAT_SUBSCRIBE_MESSAGE_REQUEST_INVALID", "消息审计摘要生成失败");
        }
    }

    private record CachedAccessToken(String token, Instant expiresAt) {
    }

    private record HttpResult(
            int statusCode,
            String body,
            Map<String, Object> requestTransportSummary,
            Map<String, Object> responseTransportSummary
    ) {
        private HttpResult(int statusCode, String body) {
            this(statusCode, body, Map.of(), Map.of());
        }
    }

    private record WechatReply(int errcode, String errmsg, String msgid) {
    }
}
