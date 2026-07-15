package com.example.hellokitty.order.runtime.verifier;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 核销登录角色视图。
 */
@Schema(description = "核销登录角色视图")
public record VerifierSessionRoleView(
        String roleCode,
        String roleName
) {
}
