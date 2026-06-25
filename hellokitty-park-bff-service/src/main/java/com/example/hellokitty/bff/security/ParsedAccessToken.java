package com.example.hellokitty.bff.security;

import java.time.Instant;

/**
 * Signed access token fields that are safe to expose in a client-readable JWT payload.
 */
public record ParsedAccessToken(
        String subject,
        String tokenId,
        Instant expiresAt
) {
}
