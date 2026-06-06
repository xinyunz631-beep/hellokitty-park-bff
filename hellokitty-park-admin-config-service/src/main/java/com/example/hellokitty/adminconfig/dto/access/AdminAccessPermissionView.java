package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;

/**
 * 后台权限资源视图。
 */
@Schema(description = "后台权限资源视图")
public record AdminAccessPermissionView(
        String permissionCode,
        String parentCode,
        String permissionType,
        String permissionName,
        String routePath,
        String component,
        String apiMethod,
        String apiPath,
        String icon,
        int sortOrder,
        boolean visible,
        String status,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
