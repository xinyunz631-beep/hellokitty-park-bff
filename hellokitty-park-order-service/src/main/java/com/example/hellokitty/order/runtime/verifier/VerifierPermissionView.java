package com.example.hellokitty.order.runtime.verifier;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 核销登录权限视图。
 */
@Schema(description = "核销登录权限视图")
public record VerifierPermissionView(
        String permissionCode,
        String permissionName
) {
}
