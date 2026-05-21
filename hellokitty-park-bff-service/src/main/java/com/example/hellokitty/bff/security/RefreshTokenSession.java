package com.example.hellokitty.bff.security;

import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;

import java.time.Instant;

/**
 * Redis 中保存的 refreshToken 会话信息。
 */
public record RefreshTokenSession(
        String subject,
        MiniProgramPlatform platform,
        String externalUserId,
        String appId,
        Instant expiresAt
) {
}
