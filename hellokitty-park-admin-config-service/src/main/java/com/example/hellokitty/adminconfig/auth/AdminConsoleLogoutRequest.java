package com.example.hellokitty.adminconfig.auth;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 管理后台登出请求。
 */
@Schema(description = "管理后台登出请求")
public record AdminConsoleLogoutRequest(
        @Schema(description = "需要一并失效的 refreshToken，可为空")
        String refreshToken
) {
}
