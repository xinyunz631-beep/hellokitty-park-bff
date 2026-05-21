package com.example.hellokitty.bff.auth;

/**
 * 小程序登录成功后的令牌响应。
 *
 * @param tokenType        令牌类型，固定为 Bearer
 * @param accessToken      短期访问令牌
 * @param expiresIn        accessToken 剩余秒数
 * @param refreshToken     刷新令牌
 * @param refreshExpiresIn refreshToken 剩余秒数
 * @param signSecret       当前会话请求签名密钥，只通过 HTTPS 返回给小程序端
 */
public record AuthTokenResponse(
        String tokenType,
        String accessToken,
        long expiresIn,
        String refreshToken,
        long refreshExpiresIn,
        String signSecret
) {
}
