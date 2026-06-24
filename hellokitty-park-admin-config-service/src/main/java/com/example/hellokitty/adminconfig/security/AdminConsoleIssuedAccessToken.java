package com.example.hellokitty.adminconfig.security;

import java.time.Instant;

/**
 * 管理后台 accessToken。
 */
public record AdminConsoleIssuedAccessToken(String token, String tokenId, Instant expiresAt) {
}
