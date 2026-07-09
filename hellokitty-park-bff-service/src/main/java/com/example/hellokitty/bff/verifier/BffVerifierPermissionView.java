package com.example.hellokitty.bff.verifier;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 商米核销登录权限视图。
 */
@Schema(description = "商米核销登录权限视图")
public record BffVerifierPermissionView(
        String permissionCode,
        String permissionName
) {
}
