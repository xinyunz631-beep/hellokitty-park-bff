package com.example.hellokitty.order.runtime.verifier;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 核销应用账号密码登录请求。
 */
@Schema(description = "核销应用登录请求")
public record VerifierLoginRequest(
        @NotBlank(message = "用户名不能为空")
        String username,

        @NotBlank(message = "密码不能为空")
        String password
) {
}
