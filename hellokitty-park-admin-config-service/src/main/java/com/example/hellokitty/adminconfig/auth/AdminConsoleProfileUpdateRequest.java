package com.example.hellokitty.adminconfig.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 当前后台账号更新个人资料请求。
 */
@Schema(description = "当前后台账号更新个人资料请求")
public record AdminConsoleProfileUpdateRequest(
        @Schema(description = "展示名称")
        @NotBlank(message = "展示名称不能为空")
        @Size(max = 128, message = "展示名称不能超过 128 位")
        String displayName,

        @Schema(description = "手机号")
        @Size(max = 32, message = "手机号不能超过 32 位")
        String phone,

        @Schema(description = "邮箱")
        @Email(message = "邮箱格式不正确")
        @Size(max = 128, message = "邮箱不能超过 128 位")
        String email
) {
}
