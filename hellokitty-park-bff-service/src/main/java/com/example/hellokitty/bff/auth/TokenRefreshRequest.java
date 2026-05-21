package com.example.hellokitty.bff.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * 刷新登录令牌请求。
 *
 * @param refreshToken 登录时返回的刷新令牌
 */
public record TokenRefreshRequest(
        @NotBlank(message = "刷新令牌不能为空")
        String refreshToken
) {
}
