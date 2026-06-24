package com.example.hellokitty.adminconfig.security;

import java.time.Instant;

/**
 * 管理后台鉴权通过后的当前用户。
 */
public record AdminConsoleUser(
        String accountNo,
        String username,
        String displayName,
        String tokenId,
        Instant expiresAt,
        boolean superAdmin
) {
}
