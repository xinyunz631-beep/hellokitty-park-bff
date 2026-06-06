package com.example.hellokitty.adminconfig.auth;

import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountPermissionView;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 管理后台登录令牌响应。
 */
@Schema(description = "管理后台登录令牌响应")
public record AdminConsoleTokenResponse(
        String tokenType,
        String accessToken,
        long expiresIn,
        String refreshToken,
        long refreshExpiresIn,
        AdminAccessAccountPermissionView user
) {
}
