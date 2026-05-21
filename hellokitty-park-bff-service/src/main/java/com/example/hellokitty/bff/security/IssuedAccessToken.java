package com.example.hellokitty.bff.security;

import java.time.Instant;

/**
 * BFF 签发的 accessToken 及其元信息。
 */
public record IssuedAccessToken(String token, String tokenId, Instant expiresAt) {
}
