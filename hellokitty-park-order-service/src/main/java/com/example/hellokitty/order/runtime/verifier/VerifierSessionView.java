package com.example.hellokitty.order.runtime.verifier;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 核销应用登录态视图。
 */
@Schema(description = "核销应用登录态视图")
public record VerifierSessionView(
        VerifierAccountView account,
        List<VerifierSessionRoleView> roles,
        List<VerifierPermissionView> permissions
) {
}
