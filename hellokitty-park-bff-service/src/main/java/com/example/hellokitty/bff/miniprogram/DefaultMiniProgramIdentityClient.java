package com.example.hellokitty.bff.miniprogram;

import com.alipay.api.AlipayApiException;
import com.alipay.api.internal.util.AlipayEncrypt;
import com.alipay.api.internal.util.AlipaySignature;
import com.example.hellokitty.bff.security.MiniProgramSecurityProperties;
import com.example.hellokitty.common.error.BizException;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 对接微信、支付宝小程序官方登录和手机号授权接口。
 */
@Service
public class DefaultMiniProgramIdentityClient implements MiniProgramIdentityClient {

    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE = new ParameterizedTypeReference<>() {
    };

    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private static final DateTimeFormatter ALIPAY_TIMESTAMP_FORMATTER = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.of("Asia/Shanghai"));

    private static final Duration WECHAT_TOKEN_REFRESH_MARGIN = Duration.ofMinutes(5);

    private static final String ALIPAY_AES = "AES";

    private static final String DEFAULT_ALIPAY_SIGN_TYPE = "RSA2";

    private static final String DEFAULT_COUNTRY_CODE = "86";

    private final MiniProgramSecurityProperties properties;

    private final RestClient restClient;

    private final ObjectMapper objectMapper;

    private final Object wechatAccessTokenLock = new Object();

    private final Map<String, CachedWechatAccessToken> cachedWechatAccessTokens = new ConcurrentHashMap<>();

    public DefaultMiniProgramIdentityClient(MiniProgramSecurityProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder().build();
    }

    @Override
    public MiniProgramIdentity exchangeCode(MiniProgramPlatform platform, String appId, String code) {
        return switch (platform) {
            case WECHAT -> exchangeWechat(appId, code);
            case ALIPAY -> exchangeAlipay(appId, code);
        };
    }

    @Override
    public MiniProgramPhoneNumber getPhoneNumber(
            MiniProgramPlatform platform,
            String appId,
            MiniProgramPhoneCredential credential
    ) {
        return switch (platform) {
            case WECHAT -> exchangeWechatPhone(appId, credential);
            case ALIPAY -> exchangeAlipayPhone(appId, credential);
        };
    }

    private MiniProgramIdentity exchangeWechat(String requestAppId, String code) {
        MiniProgramSecurityProperties.Wechat wechat = properties.getMiniProgram().getWechat();
        WechatCredential credential = resolveWechatCredential(requestAppId);
        if (!StringUtils.hasText(credential.appId()) || !StringUtils.hasText(credential.appSecret())) {
            return mockOrFail(MiniProgramPlatform.WECHAT, credential.appId(), code, "微信小程序 appId/appSecret 未配置");
        }

        URI uri = UriComponentsBuilder.fromUriString(wechat.getCode2SessionUrl())
                .queryParam("appid", credential.appId())
                .queryParam("secret", credential.appSecret())
                .queryParam("js_code", code)
                .queryParam("grant_type", "authorization_code")
                .build()
                .toUri();

        String responseBody = restClient.get()
                .uri(uri)
                .retrieve()
                .body(String.class);

        if (!StringUtils.hasText(responseBody)) {
            throw new BizException("MINI_PROGRAM_WECHAT_EMPTY_RESPONSE", "微信登录接口返回为空");
        }
        Map<String, Object> response = parseJsonMap(
                responseBody,
                "MINI_PROGRAM_WECHAT_RESPONSE_INVALID",
                "微信登录接口返回格式不正确"
        );
        Object errcode = response.get("errcode");
        if (errcode != null && !"0".equals(String.valueOf(errcode))) {
            throw new BizException("MINI_PROGRAM_WECHAT_LOGIN_FAILED",
                    "微信登录失败: " + firstText(asString(response.get("errmsg")), String.valueOf(errcode)));
        }

        String openId = asString(response.get("openid"));
        if (!StringUtils.hasText(openId)) {
            throw new BizException("MINI_PROGRAM_WECHAT_OPENID_MISSING", "微信登录未返回 openid");
        }
        return new MiniProgramIdentity(
                MiniProgramPlatform.WECHAT,
                credential.appId(),
                openId,
                asString(response.get("unionid")),
                asString(response.get("session_key"))
        );
    }

    private MiniProgramPhoneNumber exchangeWechatPhone(String requestAppId, MiniProgramPhoneCredential credential) {
        String code = credential == null ? "" : credential.code();
        if (!StringUtils.hasText(code)) {
            throw new BizException("MINI_PROGRAM_WECHAT_PHONE_CODE_REQUIRED", "微信手机号授权 code 不能为空");
        }

        MiniProgramSecurityProperties.Wechat wechat = properties.getMiniProgram().getWechat();
        WechatCredential wechatCredential = resolveWechatCredential(requestAppId);
        if (!StringUtils.hasText(wechatCredential.appId()) || !StringUtils.hasText(wechatCredential.appSecret())) {
            return mockPhoneOrFail(
                    MiniProgramPlatform.WECHAT,
                    wechatCredential.appId(),
                    credential,
                    "微信小程序 appId/appSecret 未配置"
            );
        }

        URI uri = UriComponentsBuilder.fromUriString(wechat.getPhoneNumberUrl())
                .queryParam("access_token", wechatAccessToken(wechatCredential, wechat))
                .build()
                .toUri();

        String responseBody = postWechatJson(
                uri,
                jsonBody(
                        Map.of("code", code),
                        "MINI_PROGRAM_WECHAT_PHONE_REQUEST_INVALID",
                        "微信手机号接口请求报文生成失败"
                ),
                "MINI_PROGRAM_WECHAT_PHONE_HTTP_ERROR",
                "微信手机号接口请求失败"
        );

        if (!StringUtils.hasText(responseBody)) {
            throw new BizException("MINI_PROGRAM_WECHAT_PHONE_EMPTY_RESPONSE", "微信手机号接口返回为空");
        }
        Map<String, Object> response = parseJsonMap(
                responseBody,
                "MINI_PROGRAM_WECHAT_PHONE_RESPONSE_INVALID",
                "微信手机号接口返回格式不正确"
        );
        Object errcode = response.get("errcode");
        if (errcode != null && !"0".equals(String.valueOf(errcode))) {
            throw new BizException("MINI_PROGRAM_WECHAT_PHONE_FAILED",
                    "微信手机号授权失败: " + firstText(asString(response.get("errmsg")), String.valueOf(errcode)));
        }

        Map<String, Object> phoneInfo = nestedMap(response, "phone_info");
        String phoneNumber = asString(phoneInfo.get("phoneNumber"));
        String purePhoneNumber = asString(phoneInfo.get("purePhoneNumber"));
        String countryCode = asString(phoneInfo.get("countryCode"));
        if (!StringUtils.hasText(phoneNumber) && !StringUtils.hasText(purePhoneNumber)) {
            throw new BizException("MINI_PROGRAM_WECHAT_PHONE_MISSING", "微信手机号接口未返回手机号");
        }
        return new MiniProgramPhoneNumber(
                MiniProgramPlatform.WECHAT,
                wechatCredential.appId(),
                firstText(phoneNumber, purePhoneNumber),
                firstText(purePhoneNumber, phoneNumber),
                firstText(countryCode, DEFAULT_COUNTRY_CODE)
        );
    }

    private String wechatAccessToken(WechatCredential credential, MiniProgramSecurityProperties.Wechat wechat) {
        CachedWechatAccessToken cached = cachedWechatAccessTokens.get(credential.appId());
        if (cached != null && cached.validFor(credential.appId())) {
            return cached.token();
        }

        synchronized (wechatAccessTokenLock) {
            cached = cachedWechatAccessTokens.get(credential.appId());
            if (cached != null && cached.validFor(credential.appId())) {
                return cached.token();
            }

            String responseBody = postWechatJson(
                    URI.create(wechat.getStableAccessTokenUrl()),
                    jsonBody(
                            Map.of(
                                    "grant_type", "client_credential",
                                    "appid", credential.appId(),
                                    "secret", credential.appSecret(),
                                    "force_refresh", false
                            ),
                            "MINI_PROGRAM_WECHAT_TOKEN_REQUEST_INVALID",
                            "微信 stable_token 请求报文生成失败"
                    ),
                    "MINI_PROGRAM_WECHAT_TOKEN_HTTP_ERROR",
                    "微信 stable_token 请求失败"
            );

            if (!StringUtils.hasText(responseBody)) {
                throw new BizException("MINI_PROGRAM_WECHAT_TOKEN_EMPTY_RESPONSE", "微信 stable_token 接口返回为空");
            }
            Map<String, Object> response = parseJsonMap(
                    responseBody,
                    "MINI_PROGRAM_WECHAT_TOKEN_RESPONSE_INVALID",
                    "微信 stable_token 接口返回格式不正确"
            );
            Object errcode = response.get("errcode");
            if (errcode != null && !"0".equals(String.valueOf(errcode))) {
                throw new BizException("MINI_PROGRAM_WECHAT_TOKEN_FAILED",
                        "微信 stable_token 获取失败: " + firstText(asString(response.get("errmsg")), String.valueOf(errcode)));
            }

            String token = asString(response.get("access_token"));
            if (!StringUtils.hasText(token)) {
                throw new BizException("MINI_PROGRAM_WECHAT_TOKEN_MISSING", "微信 stable_token 未返回 access_token");
            }
            long expiresIn = Math.max(60L, asLong(response.get("expires_in"), 7200L)
                    - WECHAT_TOKEN_REFRESH_MARGIN.toSeconds());
            cachedWechatAccessTokens.put(
                    credential.appId(),
                    new CachedWechatAccessToken(credential.appId(), token, Instant.now().plusSeconds(expiresIn))
            );
            return token;
        }
    }

    private WechatCredential resolveWechatCredential(String requestAppId) {
        MiniProgramSecurityProperties.Wechat wechat = properties.getMiniProgram().getWechat();
        if (StringUtils.hasText(requestAppId)) {
            WechatCredential credential = findWechatCredential(wechat, requestAppId);
            if (credential == null) {
                throw new BizException(
                        "MINI_PROGRAM_WECHAT_APP_NOT_CONFIGURED",
                        "微信小程序 appId 未配置: " + requestAppId
                );
            }
            return credential;
        }

        String activeApp = firstText(wechat.getActiveApp());
        if (StringUtils.hasText(activeApp)) {
            WechatCredential credential = findWechatCredentialByAliasOrAppId(wechat, activeApp);
            if (credential == null) {
                throw new BizException(
                        "MINI_PROGRAM_WECHAT_ACTIVE_APP_NOT_CONFIGURED",
                        "微信小程序默认配置未找到: " + activeApp
                );
            }
            return credential;
        }

        String defaultAppId = firstText(wechat.getAppId());
        if (!StringUtils.hasText(defaultAppId)) {
            return new WechatCredential("", "");
        }
        WechatCredential credential = findWechatCredential(wechat, defaultAppId);
        return credential == null ? new WechatCredential(defaultAppId, firstText(wechat.getAppSecret())) : credential;
    }

    private WechatCredential findWechatCredentialByAliasOrAppId(MiniProgramSecurityProperties.Wechat wechat, String aliasOrAppId) {
        if (!StringUtils.hasText(aliasOrAppId)) {
            return null;
        }
        for (MiniProgramSecurityProperties.Wechat.AppCredential credential : wechat.getApps()) {
            if (credential == null) {
                continue;
            }
            if (aliasOrAppId.equals(credential.getName()) || aliasOrAppId.equals(credential.getAppId())) {
                return new WechatCredential(firstText(credential.getAppId()), firstText(credential.getAppSecret()));
            }
        }
        return findWechatCredential(wechat, aliasOrAppId);
    }

    private WechatCredential findWechatCredential(MiniProgramSecurityProperties.Wechat wechat, String appId) {
        if (!StringUtils.hasText(appId)) {
            return null;
        }
        for (MiniProgramSecurityProperties.Wechat.AppCredential credential : wechat.getApps()) {
            if (credential != null && appId.equals(credential.getAppId())) {
                return new WechatCredential(appId, firstText(credential.getAppSecret()));
            }
        }
        if (wechat.getCredentials().containsKey(appId)) {
            return new WechatCredential(appId, firstText(wechat.getCredentials().get(appId)));
        }
        if (appId.equals(wechat.getAppId())) {
            return new WechatCredential(appId, firstText(wechat.getAppSecret()));
        }
        return null;
    }

    private MiniProgramIdentity exchangeAlipay(String requestAppId, String code) {
        MiniProgramSecurityProperties.Alipay alipay = properties.getMiniProgram().getAlipay();
        String appId = firstText(requestAppId, alipay.getAppId());
        if (!StringUtils.hasText(appId) || !StringUtils.hasText(alipay.getPrivateKey())) {
            return mockOrFail(MiniProgramPlatform.ALIPAY, appId, code, "支付宝小程序 appId/privateKey 未配置");
        }

        Map<String, String> params = new TreeMap<>();
        params.put("app_id", appId);
        params.put("method", "alipay.system.oauth.token");
        params.put("format", "JSON");
        params.put("charset", StandardCharsets.UTF_8.name());
        params.put("sign_type", "RSA2");
        params.put("timestamp", ALIPAY_TIMESTAMP_FORMATTER.format(Instant.now()));
        params.put("version", "1.0");
        params.put("grant_type", "authorization_code");
        params.put("code", code);
        params.put("sign", rsa2Sign(signContent(params), alipay.getPrivateKey()));

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        params.forEach(form::add);

        Map<String, Object> response = restClient.post()
                .uri(alipay.getGatewayUrl())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(MAP_TYPE);

        Map<String, Object> tokenResponse = nestedMap(response, "alipay_system_oauth_token_response");
        if (tokenResponse.isEmpty()) {
            Map<String, Object> errorResponse = nestedMap(response, "error_response");
            throw new BizException("MINI_PROGRAM_ALIPAY_LOGIN_FAILED",
                    "支付宝登录失败: " + firstText(asString(errorResponse.get("sub_msg")), asString(errorResponse.get("msg"))));
        }

        String userId = firstText(asString(tokenResponse.get("user_id")), asString(tokenResponse.get("open_id")));
        if (!StringUtils.hasText(userId)) {
            throw new BizException("MINI_PROGRAM_ALIPAY_USER_ID_MISSING", "支付宝登录未返回 user_id");
        }
        return new MiniProgramIdentity(MiniProgramPlatform.ALIPAY, appId, userId, "", "");
    }

    private MiniProgramPhoneNumber exchangeAlipayPhone(String requestAppId, MiniProgramPhoneCredential credential) {
        String rawResponse = credential == null ? "" : firstText(credential.response(), credential.encryptedData());
        if (!StringUtils.hasText(rawResponse)) {
            throw new BizException(
                    "MINI_PROGRAM_ALIPAY_PHONE_RESPONSE_REQUIRED",
                    "支付宝手机号授权 response/encryptedData 不能为空"
            );
        }

        MiniProgramSecurityProperties.Alipay alipay = properties.getMiniProgram().getAlipay();
        String appId = firstText(requestAppId, alipay.getAppId());
        if (!StringUtils.hasText(appId) || !StringUtils.hasText(alipay.getEncryptKey())) {
            return mockPhoneOrFail(MiniProgramPlatform.ALIPAY, appId, credential, "支付宝小程序 appId/encryptKey 未配置");
        }

        AlipayEncryptedPhoneMessage phoneMessage = alipayEncryptedPhoneMessage(rawResponse, credential);
        verifyAlipayPhoneSignature(phoneMessage, alipay);
        String decryptedContent = decryptAlipayPhoneContent(phoneMessage.encryptedContent(), alipay.getEncryptKey());
        Map<String, Object> response = parseJsonMap(
                decryptedContent,
                "MINI_PROGRAM_ALIPAY_PHONE_RESPONSE_INVALID",
                "支付宝手机号授权响应格式不正确"
        );

        Map<String, Object> phonePayload = alipayPhonePayload(response);
        String phone = firstText(
                asString(phonePayload.get("mobile")),
                asString(phonePayload.get("phoneNumber")),
                asString(phonePayload.get("purePhoneNumber")),
                asString(phonePayload.get("phone")),
                asString(phonePayload.get("phone_number")),
                asString(phonePayload.get("pure_phone_number"))
        );
        if (!StringUtils.hasText(phone)) {
            throw new BizException("MINI_PROGRAM_ALIPAY_PHONE_MISSING", "支付宝手机号授权响应未返回手机号");
        }

        String countryCode = firstText(
                asString(phonePayload.get("countryCode")),
                asString(phonePayload.get("country_code")),
                DEFAULT_COUNTRY_CODE
        );
        return new MiniProgramPhoneNumber(MiniProgramPlatform.ALIPAY, appId, phone, phone, countryCode);
    }

    private AlipayEncryptedPhoneMessage alipayEncryptedPhoneMessage(
            String rawResponse,
            MiniProgramPhoneCredential credential
    ) {
        String encryptedContent = rawResponse;
        String sign = credential == null ? "" : credential.sign();
        String signType = credential == null ? "" : credential.signType();

        String trimmed = rawResponse.trim();
        if (trimmed.startsWith("{")) {
            Map<String, Object> payload = parseJsonMap(
                    trimmed,
                    "MINI_PROGRAM_ALIPAY_PHONE_MESSAGE_INVALID",
                    "支付宝手机号授权报文格式不正确"
            );
            String nestedContent = firstText(
                    asString(payload.get("response")),
                    asString(payload.get("encryptedData")),
                    asString(payload.get("encrypted_data"))
            );
            if (StringUtils.hasText(nestedContent)) {
                encryptedContent = nestedContent;
                sign = firstText(sign, asString(payload.get("sign")));
                signType = firstText(signType, asString(payload.get("signType")), asString(payload.get("sign_type")));
            }
        }

        if (!StringUtils.hasText(encryptedContent)) {
            throw new BizException(
                    "MINI_PROGRAM_ALIPAY_PHONE_RESPONSE_REQUIRED",
                    "支付宝手机号授权 response/encryptedData 不能为空"
            );
        }
        return new AlipayEncryptedPhoneMessage(encryptedContent, sign, signType);
    }

    private void verifyAlipayPhoneSignature(
            AlipayEncryptedPhoneMessage phoneMessage,
            MiniProgramSecurityProperties.Alipay alipay
    ) {
        if (!StringUtils.hasText(phoneMessage.sign())
                || !StringUtils.hasText(alipay.getAlipayPublicKey())) {
            return;
        }
        try {
            String signType = firstText(phoneMessage.signType(), alipay.getSignType(), DEFAULT_ALIPAY_SIGN_TYPE);
            Map<String, String> params = new TreeMap<>();
            params.put("response", phoneMessage.encryptedContent());
            params.put("sign", phoneMessage.sign());
            boolean valid = AlipaySignature.rsaCheckV1(
                    params,
                    alipay.getAlipayPublicKey(),
                    StandardCharsets.UTF_8.name(),
                    signType
            ) || AlipaySignature.verify(
                    phoneMessage.encryptedContent(),
                    phoneMessage.sign(),
                    alipay.getAlipayPublicKey(),
                    StandardCharsets.UTF_8.name(),
                    signType
            );
            if (!valid) {
                throw new BizException("MINI_PROGRAM_ALIPAY_PHONE_SIGN_INVALID", "支付宝手机号授权响应验签失败");
            }
        } catch (AlipayApiException exception) {
            throw new BizException("MINI_PROGRAM_ALIPAY_PHONE_SIGN_FAILED", "支付宝手机号授权响应验签异常");
        }
    }

    private String decryptAlipayPhoneContent(String encryptedContent, String encryptKey) {
        try {
            return AlipayEncrypt.decryptContent(
                    encryptedContent,
                    ALIPAY_AES,
                    encryptKey,
                    StandardCharsets.UTF_8.name()
            );
        } catch (AlipayApiException exception) {
            throw new BizException("MINI_PROGRAM_ALIPAY_PHONE_DECRYPT_FAILED", "支付宝手机号授权响应解密失败");
        }
    }

    private Map<String, Object> alipayPhonePayload(Map<String, Object> response) {
        String nestedResponse = asString(response.get("response"));
        if (StringUtils.hasText(nestedResponse) && nestedResponse.trim().startsWith("{")) {
            return parseJsonMap(
                    nestedResponse,
                    "MINI_PROGRAM_ALIPAY_PHONE_RESPONSE_INVALID",
                    "支付宝手机号授权响应格式不正确"
            );
        }
        return response;
    }

    private Map<String, Object> parseJsonMap(String responseBody, String errorCode, String errorMessage) {
        try {
            return objectMapper.readValue(responseBody, JSON_MAP_TYPE);
        } catch (JacksonException exception) {
            throw new BizException(errorCode, errorMessage);
        }
    }

    private String jsonBody(Map<String, Object> payload, String errorCode, String errorMessage) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JacksonException exception) {
            throw new BizException(errorCode, errorMessage);
        }
    }

    private String postWechatJson(URI uri, String requestBody, String errorCode, String errorMessage) {
        byte[] bodyBytes = requestBody.getBytes(StandardCharsets.UTF_8);
        try {
            return restClient.post()
                    .uri(uri)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(bodyBytes.length))
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException exception) {
            throw new BizException(
                    errorCode,
                    errorMessage + ": HTTP " + exception.getStatusCode().value()
                            + upstreamErrorMessage(exception.getResponseBodyAsString(StandardCharsets.UTF_8))
            );
        }
    }

    private String upstreamErrorMessage(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            return "";
        }
        try {
            Map<String, Object> response = objectMapper.readValue(responseBody, JSON_MAP_TYPE);
            String errmsg = firstText(asString(response.get("errmsg")), asString(response.get("errcode")));
            return StringUtils.hasText(errmsg) ? ": " + errmsg : "";
        } catch (JacksonException exception) {
            return ": " + abbreviated(responseBody.trim(), 200);
        }
    }

    private String abbreviated(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        return value.substring(0, maxLength) + "...";
    }

    private MiniProgramIdentity mockOrFail(MiniProgramPlatform platform, String appId, String code, String message) {
        if (!properties.getMiniProgram().isMockEnabled()) {
            throw new BizException("MINI_PROGRAM_CONFIG_MISSING", message);
        }
        String resolvedAppId = firstText(appId, "dev-mini-program");
        String externalUserId = "dev-" + platform.name().toLowerCase() + "-" + sha256(resolvedAppId + ":" + code).substring(0, 24);
        return new MiniProgramIdentity(platform, resolvedAppId, externalUserId, "", "dev-session-key");
    }

    private MiniProgramPhoneNumber mockPhoneOrFail(
            MiniProgramPlatform platform,
            String appId,
            MiniProgramPhoneCredential credential,
            String message
    ) {
        if (!properties.getMiniProgram().isMockEnabled()) {
            throw new BizException("MINI_PROGRAM_CONFIG_MISSING", message);
        }
        String resolvedAppId = firstText(appId, "dev-mini-program");
        String seed = resolvedAppId + ":" + (credential == null ? "mock" : firstText(
                credential.code(),
                credential.response(),
                credential.encryptedData(),
                "mock"
        ));
        String phone = mockPhone(seed);
        return new MiniProgramPhoneNumber(platform, resolvedAppId, phone, phone, DEFAULT_COUNTRY_CODE);
    }

    private String rsa2Sign(String content, String privateKeyText) {
        try {
            PrivateKey privateKey = readPrivateKey(privateKeyText);
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey);
            signature.update(content.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signature.sign());
        } catch (GeneralSecurityException exception) {
            throw new BizException("MINI_PROGRAM_ALIPAY_SIGN_FAILED", "支付宝登录请求签名失败");
        }
    }

    private PrivateKey readPrivateKey(String privateKeyText) throws GeneralSecurityException {
        String normalized = privateKeyText
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        byte[] keyBytes = Base64.getDecoder().decode(normalized);
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
    }

    private String signContent(Map<String, String> params) {
        return params.entrySet().stream()
                .filter(entry -> StringUtils.hasText(entry.getValue()))
                .filter(entry -> !"sign".equals(entry.getKey()))
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("&"));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> nestedMap(Map<String, Object> response, String key) {
        if (response == null || !(response.get(key) instanceof Map<?, ?> value)) {
            return Map.of();
        }
        Map<String, Object> result = new LinkedHashMap<>();
        value.forEach((nestedKey, nestedValue) -> result.put(String.valueOf(nestedKey), nestedValue));
        return result;
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new BizException("MINI_PROGRAM_HASH_FAILED", "生成开发登录身份失败");
        }
    }

    private String mockPhone(String seed) {
        long suffix = Math.abs((long) seed.hashCode()) % 100_000_000L;
        return "130" + String.format(Locale.ROOT, "%08d", suffix);
    }

    private String firstText(String first, String... more) {
        if (StringUtils.hasText(first)) {
            return first;
        }
        for (String value : more) {
            if (StringUtils.hasText(value)) {
                return value;
            }
        }
        return "";
    }

    private String asString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private long asLong(Object value, long defaultValue) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(asString(value));
        } catch (NumberFormatException exception) {
            return defaultValue;
        }
    }

    private record AlipayEncryptedPhoneMessage(String encryptedContent, String sign, String signType) {
    }

    private record WechatCredential(String appId, String appSecret) {
    }

    private record CachedWechatAccessToken(String appId, String token, Instant expiresAt) {

        private boolean validFor(String requestAppId) {
            return appId.equals(requestAppId) && expiresAt.isAfter(Instant.now());
        }
    }
}
