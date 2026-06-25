package com.example.hellokitty.adminconfig.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 管理后台刷新令牌请求。
 */
@Schema(description = "管理后台刷新令牌请求")
public record AdminConsoleRefreshRequest(
        @Schema(description = "refreshToken")
        @NotBlank(message = "刷新令牌不能为空")
        String refreshToken
) {
}
