package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 后台登录态会话视图。
 */
@Schema(description = "后台登录态会话视图")
public record AdminAccessSessionView(
        AdminAccessAccountView account,
        List<AdminAccessSessionRoleView> roles,
        List<AdminAccessSessionPermissionView> permissions
) {
}
