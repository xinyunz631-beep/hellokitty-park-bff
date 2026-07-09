package com.example.hellokitty.bff.verifier;

import com.example.hellokitty.bff.security.AuthenticatedVerifier;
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
import java.time.Instant;
import java.util.Base64;
import java.util.Map;

/**
 * 校验 admin-config 签发的商米核销 JWT，算法与 {@code AdminConsoleJwtTokenService} 一致。
 */
@Service
public class VerifierJwtTokenService {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final VerifierAuthProperties properties;

    private final ObjectMapper objectMapper;

    public VerifierJwtTokenService(VerifierAuthProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public AuthenticatedVerifier parse(String token) {
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            throw new BizException("VERIFIER_AUTH_TOKEN_INVALID", "核销登录令牌格式不正确");
        }
        String signingInput = parts[0] + "." + parts[1];
        String expectedSignature = hmacSha256(signingInput);
        if (!MessageDigest.isEqual(expectedSignature.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8))) {
            throw new BizException("VERIFIER_AUTH_TOKEN_INVALID", "核销登录令牌签名不正确");
        }

        Map<String, Object> payload = decodeJson(parts[1]);
        if (!properties.getJwt().getIssuer().equals(asString(payload.get("iss")))) {
            throw new BizException("VERIFIER_AUTH_TOKEN_INVALID", "核销登录令牌签发方不正确");
        }
        Instant expiresAt = Instant.ofEpochSecond(asLong(payload.get("exp")));
        if (!expiresAt.isAfter(Instant.now())) {
            throw new BizException("VERIFIER_AUTH_TOKEN_EXPIRED", "核销登录令牌已过期");
        }
        return new AuthenticatedVerifier(
                requireText(payload, "sub"),
                requireText(payload, "username"),
                requireText(payload, "jti"),
                expiresAt
        );
    }

    private Map<String, Object> decodeJson(String base64Url) {
        try {
            return objectMapper.readValue(Base64.getUrlDecoder().decode(base64Url), MAP_TYPE);
        } catch (IllegalArgumentException | JacksonException exception) {
            throw new BizException("VERIFIER_AUTH_TOKEN_INVALID", "核销登录令牌内容不正确");
        }
    }

    private String hmacSha256(String value) {
        String secret = properties.getJwt().getSecret();
        if (!StringUtils.hasText(secret)) {
            throw new BizException("VERIFIER_AUTH_TOKEN_SECRET_MISSING", "核销登录令牌签名密钥未配置");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new BizException("VERIFIER_AUTH_TOKEN_SIGN_FAILED", "核销登录令牌签名校验失败");
        }
    }

    private String requireText(Map<String, Object> payload, String key) {
        String value = asString(payload.get(key));
        if (!StringUtils.hasText(value)) {
            throw new BizException("VERIFIER_AUTH_TOKEN_INVALID", "核销登录令牌缺少必要字段");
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
        throw new BizException("VERIFIER_AUTH_TOKEN_INVALID", "核销登录令牌时间字段不正确");
    }
}
