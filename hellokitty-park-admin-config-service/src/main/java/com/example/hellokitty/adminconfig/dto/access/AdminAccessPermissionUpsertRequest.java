package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 后台权限资源保存请求。
 */
@Schema(description = "后台权限资源保存请求")
public record AdminAccessPermissionUpsertRequest(
        @Schema(description = "权限编码")
        @NotBlank(message = "权限编码不能为空")
        String permissionCode,

        @Schema(description = "父级权限编码，根节点为空")
        String parentCode,

        @Schema(description = "权限类型：MENU/BUTTON/API")
        String permissionType,

        @Schema(description = "权限名称")
        @NotBlank(message = "权限名称不能为空")
        String permissionName,

        @Schema(description = "前端路由路径")
        String routePath,

        @Schema(description = "前端组件路径")
        String component,

        @Schema(description = "接口方法")
        String apiMethod,

        @Schema(description = "接口路径")
        String apiPath,

        @Schema(description = "图标")
        String icon,

        @Schema(description = "排序值")
        Integer sortOrder,

        @Schema(description = "菜单是否可见")
        Boolean visible,

        @Schema(description = "状态：ENABLED/DISABLED")
        String status,

        @Schema(description = "说明")
        String description,

        @Schema(description = "更新人")
        String updatedBy
) {
}
