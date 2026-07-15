package com.example.hellokitty.order.runtime.verifier;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 核销登录账号视图。
 */
@Schema(description = "核销登录账号视图")
public record VerifierAccountView(
        String accountNo,
        String username,
        String displayName,
        String status
) {
}
