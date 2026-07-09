package com.example.hellokitty.bff.security;

import java.time.Instant;

/**
 * 已通过 admin-console JWT 校验的商米核销操作员。
 */
public record AuthenticatedVerifier(
        String accountNo,
        String username,
        String tokenId,
        Instant expiresAt
) {
}
