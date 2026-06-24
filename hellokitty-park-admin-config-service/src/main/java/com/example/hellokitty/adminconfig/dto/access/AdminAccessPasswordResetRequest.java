package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 后台账号密码重置请求。
 */
@Schema(description = "后台账号密码重置请求")
public record AdminAccessPasswordResetRequest(
        @Schema(description = "新密码")
        @NotBlank(message = "新密码不能为空")
        @Size(min = 8, max = 128, message = "密码长度必须在 8 到 128 位之间")
        String newPassword,

        @Schema(description = "更新人")
        String updatedBy
) {
}
