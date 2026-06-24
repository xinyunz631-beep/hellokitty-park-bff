package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.util.List;

/**
 * 后台角色保存请求。
 */
@Schema(description = "后台角色保存请求")
public record AdminAccessRoleUpsertRequest(
        @Schema(description = "角色编码")
        @NotBlank(message = "角色编码不能为空")
        String roleCode,

        @Schema(description = "角色名称")
        @NotBlank(message = "角色名称不能为空")
        String roleName,

        @Schema(description = "角色类型：SYSTEM/CUSTOM")
        String roleType,

        @Schema(description = "数据范围：ALL/SELF/DEPT/CUSTOM")
        String dataScope,

        @Schema(description = "排序值")
        Integer sortOrder,

        @Schema(description = "状态：ENABLED/DISABLED")
        String status,

        @Schema(description = "角色说明")
        String description,

        @Schema(description = "权限编码列表")
        List<String> permissionCodes,

        @Schema(description = "更新人")
        String updatedBy
) {
}
