package com.example.hellokitty.adminconfig.dto.access;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 后台账号保存请求。
 */
@Schema(description = "后台账号保存请求")
public record AdminAccessAccountUpsertRequest(
        @Schema(description = "账号编号，新增时可为空")
        String accountNo,

        @Schema(description = "登录用户名")
        @NotBlank(message = "用户名不能为空")
        String username,

        @Schema(description = "显示名称")
        @NotBlank(message = "显示名称不能为空")
        String displayName,

        @Schema(description = "手机号")
        String phone,

        @Schema(description = "邮箱")
        String email,

        @Schema(description = "状态：ENABLED/DISABLED/LOCKED")
        String status,

        @Schema(description = "是否超级管理员")
        Boolean superAdmin,

        @Schema(description = "角色编码列表")
        List<String> roleCodes,

        @Schema(description = "备注")
        String remark,

        @Schema(description = "初始密码，新增账号时必填，更新账号时可为空")
        @Size(min = 8, max = 128, message = "密码长度必须在 8 到 128 位之间")
        String initialPassword,

        @Schema(description = "更新人")
        String updatedBy
) {
}
