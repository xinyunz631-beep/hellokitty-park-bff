package com.example.hellokitty.bff.security;

import com.example.hellokitty.common.error.BizException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

/**
 * 认证相关的 Redis 存储。
 */
@Service
public class AuthTokenStore {

    private static final String REFRESH_PREFIX = "hellokitty:bff:auth:refresh:";

    private static final String ACCESS_PREFIX = "hellokitty:bff:auth:access:";

    private static final String SIGN_SECRET_PREFIX = "hellokitty:bff:auth:sign-secret:";

    private static final String NONCE_PREFIX = "hellokitty:bff:auth:nonce:";

    private static final String BLACKLIST_PREFIX = "hellokitty:bff:auth:blacklist:";

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public AuthTokenStore(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 保存 refreshToken，会话值只存 token 摘要对应的 JSON。
     */
    public void saveRefreshToken(String refreshToken, RefreshTokenSession session, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(refreshKey(refreshToken), objectMapper.writeValueAsString(session), ttl);
        } catch (JacksonException exception) {
            throw new BizException("AUTH_REFRESH_TOKEN_STORE_FAILED", "保存刷新令牌失败");
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
    }

    /**
     * 查询 refreshToken 会话。
     */
    public Optional<RefreshTokenSession> findRefreshToken(String refreshToken) {
        String value;
        try {
            value = redisTemplate.opsForValue().get(refreshKey(refreshToken));
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value, RefreshTokenSession.class));
        } catch (JacksonException exception) {
            throw new BizException("AUTH_REFRESH_TOKEN_READ_FAILED", "读取刷新令牌失败");
        }
    }

    /**
     * 删除 refreshToken，用于刷新令牌轮换和登出。
     */
    public void deleteRefreshToken(String refreshToken) {
        try {
            redisTemplate.delete(refreshKey(refreshToken));
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
    }

    /**
     * 保存 accessToken 对应的服务端登录态。JWT 中只保留 jti，不直接携带 openId/userId。
     */
    public void saveAccessTokenSession(String tokenId, RefreshTokenSession session, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(accessKey(tokenId), objectMapper.writeValueAsString(session), ttl);
        } catch (JacksonException exception) {
            throw new BizException("AUTH_ACCESS_TOKEN_STORE_FAILED", "保存访问令牌会话失败");
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
    }

    /**
     * 查询 accessToken 对应的服务端登录态。
     */
    public Optional<RefreshTokenSession> findAccessTokenSession(String tokenId) {
        String value;
        try {
            value = redisTemplate.opsForValue().get(accessKey(tokenId));
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value, RefreshTokenSession.class));
        } catch (JacksonException exception) {
            throw new BizException("AUTH_ACCESS_TOKEN_READ_FAILED", "读取访问令牌会话失败");
        }
    }

    /**
     * 删除 accessToken 服务端登录态。
     */
    public void deleteAccessTokenSession(String tokenId) {
        try {
            redisTemplate.delete(accessKey(tokenId));
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
    }

    /**
     * 保存当前 accessToken 对应的接口签名密钥。
     */
    public void saveSignSecret(String tokenId, String signSecret, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(signSecretKey(tokenId), signSecret, ttl);
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
    }

    /**
     * 查询当前 accessToken 对应的接口签名密钥。
     */
    public Optional<String> findSignSecret(String tokenId) {
        try {
            return Optional.ofNullable(redisTemplate.opsForValue().get(signSecretKey(tokenId)));
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
    }

    /**
     * 删除接口签名密钥。
     */
    public void deleteSignSecret(String tokenId) {
        try {
            redisTemplate.delete(signSecretKey(tokenId));
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
    }

    /**
     * 记录 nonce，返回 false 表示短时间内重复提交。
     */
    public boolean markNonce(String tokenId, String nonce, Duration ttl) {
        String key = NONCE_PREFIX + tokenId + ":" + nonce;
        try {
            return Boolean.TRUE.equals(redisTemplate.opsForValue().setIfAbsent(key, "1", ttl));
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
    }

    /**
     * 将 accessToken 加入黑名单，便于登出后立即失效。
     */
    public void blacklist(String tokenId, Duration ttl) {
        if (!ttl.isNegative() && !ttl.isZero()) {
            try {
                redisTemplate.opsForValue().set(BLACKLIST_PREFIX + tokenId, "1", ttl);
            } catch (RuntimeException exception) {
                throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
            }
        }
    }

    /**
     * 判断 accessToken 是否已经被登出失效。
     */
    public boolean isBlacklisted(String tokenId) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_PREFIX + tokenId));
        } catch (RuntimeException exception) {
            throw new BizException("AUTH_TOKEN_STORE_UNAVAILABLE", "登录态存储不可用");
        }
    }

    private String refreshKey(String refreshToken) {
        return REFRESH_PREFIX + sha256(refreshToken);
    }

    private String accessKey(String tokenId) {
        return ACCESS_PREFIX + tokenId;
    }

    private String signSecretKey(String tokenId) {
        return SIGN_SECRET_PREFIX + tokenId;
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new BizException("AUTH_HASH_FAILED", "生成令牌摘要失败");
        }
    }
}
