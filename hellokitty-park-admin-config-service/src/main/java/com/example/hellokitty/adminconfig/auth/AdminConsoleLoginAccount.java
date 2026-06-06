package com.example.hellokitty.adminconfig.auth;

/**
 * 管理后台登录账号凭据。
 */
public record AdminConsoleLoginAccount(
        String accountNo,
        String username,
        String displayName,
        String passwordHash,
        String status,
        boolean superAdmin
) {
}
