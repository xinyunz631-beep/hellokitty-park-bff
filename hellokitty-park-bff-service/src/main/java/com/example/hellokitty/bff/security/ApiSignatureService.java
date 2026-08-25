package com.example.hellokitty.bff.security;

import com.example.hellokitty.common.error.BizException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * 高风险接口 HMAC-SHA256 签名校验。
 */
@Service
public class ApiSignatureService {

    public static final String HEADER_TIMESTAMP = "X-Timestamp";

    public static final String HEADER_NONCE = "X-Nonce";

    public static final String HEADER_BODY_SHA256 = "X-Body-Sha256";

    public static final String HEADER_SIGNATURE = "X-Signature";

    private final MiniProgramSecurityProperties properties;

    private final AuthTokenStore tokenStore;

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public ApiSignatureService(MiniProgramSecurityProperties properties, AuthTokenStore tokenStore) {
        this.properties = properties;
        this.tokenStore = tokenStore;
    }

    /**
     * 判断当前请求是否需要做签名校验。
     */
    public boolean shouldVerify(HttpServletRequest request) {
        if (!properties.getSignature().isEnabled()) {
            return false;
        }
        String path = request.getRequestURI();
        boolean publicPath = properties.getPublicPaths().stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path));
        if (publicPath) {
            return false;
        }
        boolean excludedPath = properties.getSignature().getExcludedPaths().stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path));
        if (excludedPath) {
            return false;
        }

        String method = request.getMethod().toUpperCase(Locale.ROOT);
        boolean methodMatched = properties.getSignature().getProtectedMethods().stream()
                .map(value -> value.toUpperCase(Locale.ROOT))
                .anyMatch(method::equals);
        if (!methodMatched) {
            return false;
        }

        return properties.getSignature().getProtectedPaths().stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    /**
     * 校验时间窗口、nonce、请求体摘要和 HMAC 签名。
     */
    public void verify(CachedBodyHttpServletRequest request, AuthenticatedUser user) {
        String timestamp = requireHeader(request, HEADER_TIMESTAMP);
        String nonce = requireHeader(request, HEADER_NONCE);
        String bodySha256 = requireHeader(request, HEADER_BODY_SHA256);
        String signature = requireHeader(request, HEADER_SIGNATURE);

        assertTimestamp(timestamp);
        // 部分微信运行时在 DELETE + Content-Type: application/json 且无业务体时会实际发送 "{}"，
        // 而小程序端按空串计算 X-Body-Sha256，导致 AUTH_BODY_DIGEST_INVALID。
        byte[] signedBody = normalizeSignedBody(request.getMethod(), request.cachedBody());
        String actualBodySha256 = sha256Hex(signedBody);
        if (!constantTimeEquals(actualBodySha256, bodySha256.toLowerCase(Locale.ROOT))) {
            throw new BizException("AUTH_BODY_DIGEST_INVALID", "请求体摘要不正确");
        }

        String signSecret = tokenStore.findSignSecret(user.tokenId())
                .orElseThrow(() -> new BizException("AUTH_SIGNATURE_SECRET_EXPIRED", "请求签名密钥已过期"));
        String signingText = signingText(request, timestamp, nonce, actualBodySha256);
        String expectedSignature = hmacSha256(signSecret, signingText);
        if (!constantTimeEquals(expectedSignature, signature)) {
            throw new BizException("AUTH_SIGNATURE_INVALID", "请求签名不正确");
        }
        if (!tokenStore.markNonce(user.tokenId(), nonce, properties.getSignature().getWindow())) {
            throw new BizException("AUTH_SIGNATURE_REPLAY", "请求签名 nonce 已使用");
        }
    }

    /**
     * 客户端和服务端共同使用的签名原文。
     */
    public String signingText(HttpServletRequest request, String timestamp, String nonce, String bodySha256) {
        return request.getMethod().toUpperCase(Locale.ROOT)
                + "\n" + request.getRequestURI()
                + "\n" + (request.getQueryString() == null ? "" : request.getQueryString())
                + "\n" + timestamp
                + "\n" + nonce
                + "\n" + bodySha256;
    }

    private void assertTimestamp(String timestamp) {
        long requestTime;
        try {
            requestTime = Long.parseLong(timestamp);
        } catch (NumberFormatException exception) {
            throw new BizException("AUTH_TIMESTAMP_INVALID", "请求时间戳格式不正确");
        }
        long diff = Math.abs(Instant.now().toEpochMilli() - requestTime);
        if (diff > properties.getSignature().getWindow().toMillis()) {
            throw new BizException("AUTH_TIMESTAMP_EXPIRED", "请求时间戳已过期");
        }
    }

    private String requireHeader(HttpServletRequest request, String name) {
        String value = request.getHeader(name);
        if (!StringUtils.hasText(value)) {
            throw new BizException("AUTH_SIGNATURE_HEADER_MISSING", "缺少请求签名头: " + name);
        }
        return value.trim();
    }

    /**
     * 规范化用于签名校验的请求体。
     * DELETE 无业务体时，部分客户端会发出 "{}"，与空串摘要对齐。
     */
    private byte[] normalizeSignedBody(String method, byte[] body) {
        if (body == null || body.length == 0) {
            return new byte[0];
        }
        if ("DELETE".equalsIgnoreCase(method)
                && body.length == 2
                && body[0] == '{'
                && body[1] == '}') {
            return new byte[0];
        }
        return body;
    }

    private String sha256Hex(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new BizException("AUTH_BODY_DIGEST_FAILED", "生成请求体摘要失败");
        }
    }

    private String hmacSha256(String secret, String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new BizException("AUTH_SIGNATURE_BUILD_FAILED", "生成请求签名失败");
        }
    }

    private boolean constantTimeEquals(String first, String second) {
        return MessageDigest.isEqual(
                first.getBytes(StandardCharsets.UTF_8),
                second.getBytes(StandardCharsets.UTF_8)
        );
    }
}
