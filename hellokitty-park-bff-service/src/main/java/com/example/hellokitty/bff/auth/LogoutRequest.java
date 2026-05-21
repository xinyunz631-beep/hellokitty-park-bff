package com.example.hellokitty.bff.auth;

/**
 * 登出请求。
 *
 * @param refreshToken 需要一并失效的刷新令牌，可以为空
 */
public record LogoutRequest(String refreshToken) {
}
