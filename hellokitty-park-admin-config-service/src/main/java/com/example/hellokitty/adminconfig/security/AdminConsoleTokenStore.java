package com.example.hellokitty.adminconfig.security;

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
 * 管理后台登录态 Redis 存储。
 */
@Service
public class AdminConsoleTokenStore {

    private static final String REFRESH_PREFIX = "hellokitty:admin-config:auth:refresh:";

    private static final String BLACKLIST_PREFIX = "hellokitty:admin-config:auth:blacklist:";

    private final StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper;

    public AdminConsoleTokenStore(StringRedisTemplate redisTemplate, ObjectMapper objectMapper) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    public void saveRefreshToken(String refreshToken, AdminConsoleRefreshTokenSession session, Duration ttl) {
        try {
            redisTemplate.opsForValue().set(refreshKey(refreshToken), objectMapper.writeValueAsString(session), ttl);
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_AUTH_REFRESH_TOKEN_STORE_FAILED", "保存控制台刷新令牌失败");
        } catch (RuntimeException exception) {
            throw new BizException("ADMIN_AUTH_TOKEN_STORE_UNAVAILABLE", "控制台登录态存储不可用");
        }
    }

    public Optional<AdminConsoleRefreshTokenSession> findRefreshToken(String refreshToken) {
        String value;
        try {
            value = redisTemplate.opsForValue().get(refreshKey(refreshToken));
        } catch (RuntimeException exception) {
            throw new BizException("ADMIN_AUTH_TOKEN_STORE_UNAVAILABLE", "控制台登录态存储不可用");
        }
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(value, AdminConsoleRefreshTokenSession.class));
        } catch (JacksonException exception) {
            throw new BizException("ADMIN_AUTH_REFRESH_TOKEN_READ_FAILED", "读取控制台刷新令牌失败");
        }
    }

    public void deleteRefreshToken(String refreshToken) {
        try {
            redisTemplate.delete(refreshKey(refreshToken));
        } catch (RuntimeException exception) {
            throw new BizException("ADMIN_AUTH_TOKEN_STORE_UNAVAILABLE", "控制台登录态存储不可用");
        }
    }

    public void blacklist(String tokenId, Duration ttl) {
        if (!ttl.isNegative() && !ttl.isZero()) {
            try {
                redisTemplate.opsForValue().set(BLACKLIST_PREFIX + tokenId, "1", ttl);
            } catch (RuntimeException exception) {
                throw new BizException("ADMIN_AUTH_TOKEN_STORE_UNAVAILABLE", "控制台登录态存储不可用");
            }
        }
    }

    public boolean isBlacklisted(String tokenId) {
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_PREFIX + tokenId));
        } catch (RuntimeException exception) {
            throw new BizException("ADMIN_AUTH_TOKEN_STORE_UNAVAILABLE", "控制台登录态存储不可用");
        }
    }

    private String refreshKey(String refreshToken) {
        return REFRESH_PREFIX + sha256(refreshToken);
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new BizException("ADMIN_AUTH_HASH_FAILED", "生成控制台令牌摘要失败");
        }
    }
}
