package com.example.hellokitty.adminconfig.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 管理后台登录请求。
 */
@Schema(description = "管理后台登录请求")
public record AdminConsoleLoginRequest(
        @Schema(description = "用户名")
        @NotBlank(message = "用户名不能为空")
        String username,

        @Schema(description = "密码")
        @NotBlank(message = "密码不能为空")
        String password
) {
}
