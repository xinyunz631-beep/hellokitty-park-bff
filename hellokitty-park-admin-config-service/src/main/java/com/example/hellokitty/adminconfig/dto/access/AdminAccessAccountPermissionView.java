package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 后台账号权限聚合视图。
 */
@Schema(description = "后台账号权限聚合视图")
public record AdminAccessAccountPermissionView(
        AdminAccessAccountView account,
        List<AdminAccessRoleView> roles,
        List<AdminAccessPermissionView> permissions
) {
}
