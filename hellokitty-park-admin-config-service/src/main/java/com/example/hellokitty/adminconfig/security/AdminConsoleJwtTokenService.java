package com.example.hellokitty.adminconfig.security;

import com.example.hellokitty.common.error.BizException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 管理后台 JWT 签发和校验。
 */
@Service
public class AdminConsoleJwtTokenService {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final AdminConsoleSecurityProperties properties;

    private final ObjectMapper objectMapper;

    private final SecureRandom secureRandom = new SecureRandom();

    public AdminConsoleJwtTokenService(AdminConsoleSecurityProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public AdminConsoleIssuedAccessToken issue(String accountNo, String username) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(properties.getJwt().getAccessTokenTtl());
        String tokenId = randomBase64Url(32);

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("iss", properties.getJwt().getIssuer());
        payload.put("sub", accountNo);
        payload.put("username", username);
        payload.put("jti", tokenId);
        payload.put("iat", now.getEpochSecond());
        payload.put("exp", expiresAt.getEpochSecond());

        String signingInput = base64UrlJson(header) + "." + base64UrlJson(payload);
        return new AdminConsoleIssuedAccessToken(signingInput + "." + hmacSha256(signingInput), tokenId, expiresAt);
    }

    public AdminConsoleUser parse(String token) {
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new BizException("ADMIN_AUTH_TOKEN_INVALID", "控制台登录令牌格式不正确");
        }
        String signingInput = parts[0] + "." + parts[1];
        String expectedSignature = hmacSha256(signingInput);
        if (!MessageDigest.isEqual(expectedSignature.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw new BizException("ADMIN_AUTH_TOKEN_INVALID", "控制台登录令牌签名不正确");
        }

        Map<String, Object> payload = decodeJson(parts[1]);
        if (!properties.getJwt().getIssuer().equals(asString(payload.get("iss")))) {
            throw new BizException("ADMIN_AUTH_TOKEN_INVALID", "控制台登录令牌签发方不正确");
        }
        Instant expiresAt = Instant.ofEpochSecond(asLong(payload.get("exp")));
        if (!expiresAt.isAfter(Instant.now())) {
            throw new BizException("ADMIN_AUTH_TOKEN_EXPIRED", "控制台登录令牌已过期");
        }
        return new AdminConsoleUser(requireText(payload, "sub"), requireText(payload, "username"),
                "", requireText(payload, "jti"), expiresAt, false);
    }

    public String randomBase64Url(int byteLength) {
        byte[] bytes = new byte[byteLength];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String base64UrlJson(Map<String, Object> value) {
        try {
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(objectMapper.writeValueAsBytes(value));
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_AUTH_TOKEN_BUILD_FAILED", "生成控制台登录令牌失败");
        }
    }

    private Map<String, Object> decodeJson(String base64Url) {
        try {
            return objectMapper.readValue(Base64.getUrlDecoder().decode(base64Url), MAP_TYPE);
        } catch (IllegalArgumentException | JacksonException exception) {
            throw new BizException("ADMIN_AUTH_TOKEN_INVALID", "控制台登录令牌内容不正确");
        }
    }

    private String hmacSha256(String value) {
        String secret = properties.getJwt().getSecret();
        if (!StringUtils.hasText(secret)) {
            throw new BizException("ADMIN_AUTH_TOKEN_SECRET_MISSING", "控制台登录令牌签名密钥未配置");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new BizException("ADMIN_AUTH_TOKEN_SIGN_FAILED", "控制台登录令牌签名失败");
        }
    }

    private String requireText(Map<String, Object> payload, String key) {
        String value = asString(payload.get(key));
        if (!StringUtils.hasText(value)) {
            throw new BizException("ADMIN_AUTH_TOKEN_INVALID", "控制台登录令牌缺少必要字段");
        }
        return value;
    }

    private String asString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text && StringUtils.hasText(text)) {
            return Long.parseLong(text);
        }
        throw new BizException("ADMIN_AUTH_TOKEN_INVALID", "控制台登录令牌时间字段不正确");
    }
}
