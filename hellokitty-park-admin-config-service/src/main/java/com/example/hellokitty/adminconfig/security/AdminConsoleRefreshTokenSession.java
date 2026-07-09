package com.example.hellokitty.adminconfig.security;

import java.time.Instant;

/**
 * 管理后台 refreshToken 会话。
 */
public record AdminConsoleRefreshTokenSession(
        String accountNo,
        String username,
        Instant expiresAt
) {
}
