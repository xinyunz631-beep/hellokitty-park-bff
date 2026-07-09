package com.example.hellokitty.bff.verifier;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 商米核销应用 BFF 登录请求。
 */
@Schema(description = "商米核销应用登录请求")
public record BffVerifierLoginRequest(
        @NotBlank(message = "用户名不能为空")
        String username,

        @NotBlank(message = "密码不能为空")
        String password
) {
}
