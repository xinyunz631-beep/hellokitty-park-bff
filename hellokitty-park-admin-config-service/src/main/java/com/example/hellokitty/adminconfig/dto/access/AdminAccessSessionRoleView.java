package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 后台会话角色最小视图。
 */
@Schema(description = "后台会话角色最小视图")
public record AdminAccessSessionRoleView(
        String roleCode,
        String roleName,
        String roleType,
        String status
) {
}
