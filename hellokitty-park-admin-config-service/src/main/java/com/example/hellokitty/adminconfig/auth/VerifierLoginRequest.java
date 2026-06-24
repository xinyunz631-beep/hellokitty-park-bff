package com.example.hellokitty.adminconfig.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 商米核销应用账号密码登录请求。
 */
@Schema(description = "商米核销应用登录请求")
public record VerifierLoginRequest(
        @NotBlank(message = "用户名不能为空")
        String username,

        @NotBlank(message = "密码不能为空")
        String password
) {
}
