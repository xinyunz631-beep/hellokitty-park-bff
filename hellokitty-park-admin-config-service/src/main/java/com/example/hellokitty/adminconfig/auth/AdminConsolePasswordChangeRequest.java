package com.example.hellokitty.adminconfig.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 当前后台账号修改本人密码请求。
 */
@Schema(description = "当前后台账号修改本人密码请求")
public record AdminConsolePasswordChangeRequest(
        @Schema(description = "当前密码")
        @NotBlank(message = "当前密码不能为空")
        String currentPassword,

        @Schema(description = "新密码")
        @NotBlank(message = "新密码不能为空")
        @Size(min = 8, max = 64, message = "新密码长度必须在 8 到 64 位之间")
        String newPassword,

        @Schema(description = "确认新密码")
        @NotBlank(message = "确认新密码不能为空")
        String confirmPassword
) {
}
