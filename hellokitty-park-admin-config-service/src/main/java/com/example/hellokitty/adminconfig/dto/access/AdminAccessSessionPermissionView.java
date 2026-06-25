package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 后台会话权限最小视图。
 */
@Schema(description = "后台会话权限最小视图")
public record AdminAccessSessionPermissionView(
        String permissionCode
) {
}
