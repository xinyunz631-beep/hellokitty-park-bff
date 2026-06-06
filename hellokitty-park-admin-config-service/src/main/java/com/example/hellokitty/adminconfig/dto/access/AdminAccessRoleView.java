package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * 后台角色视图。
 */
@Schema(description = "后台角色视图")
public record AdminAccessRoleView(
        String roleCode,
        String roleName,
        String roleType,
        String dataScope,
        int sortOrder,
        String status,
        String description,
        List<String> permissionCodes,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
