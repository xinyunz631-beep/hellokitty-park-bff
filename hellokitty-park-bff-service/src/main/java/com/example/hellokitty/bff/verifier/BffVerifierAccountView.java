package com.example.hellokitty.bff.verifier;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 商米核销登录账号视图。
 */
@Schema(description = "商米核销登录账号视图")
public record BffVerifierAccountView(
        String accountNo,
        String username,
        String displayName,
        String status
) {
}
