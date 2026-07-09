package com.example.hellokitty.bff.verifier;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 商米核销登录态会话视图。
 */
@Schema(description = "商米核销登录态会话视图")
public record BffVerifierSessionView(
        BffVerifierAccountView account,
        List<BffVerifierSessionRoleView> roles,
        List<BffVerifierPermissionView> permissions
) {
}
