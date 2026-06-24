package com.example.hellokitty.adminconfig.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * CRM 会员等级保存请求。
 */
@Schema(description = "CRM 会员等级保存请求")
public record CrmLevelRuleUpsertRequest(
        @Schema(description = "等级编码", example = "L1")
        @NotBlank(message = "等级编码不能为空")
        String levelCode,

        @Schema(description = "等级名称", example = "初级会员")
        @NotBlank(message = "等级名称不能为空")
        String levelName,

        @Schema(description = "等级序号", example = "1")
        @NotNull(message = "等级序号不能为空")
        Integer levelNo,

        @Schema(description = "成长值门槛", example = "0")
        @NotNull(message = "成长值门槛不能为空")
        Long growthThreshold,

        @Schema(description = "等级标识颜色", example = "#FFC23D")
        String badgeColor,

        @Schema(description = "等级图标")
        String iconUrl,

        @Schema(description = "排序值", example = "100")
        Integer sortOrder,

        @Schema(description = "状态", example = "ENABLED")
        String status,

        @Schema(description = "说明")
        String description,

        @Schema(description = "更新人", example = "admin")
        String updatedBy
) {
}
