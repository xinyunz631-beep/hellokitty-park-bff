package com.example.hellokitty.bff.verifier;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 商米核销应用登录令牌响应。
 */
@Schema(description = "商米核销应用登录令牌响应")
public record BffVerifierTokenResponse(
        String tokenType,
        String accessToken,
        long expiresIn,
        String refreshToken,
        long refreshExpiresIn,
        BffVerifierSessionView user
) {
}
