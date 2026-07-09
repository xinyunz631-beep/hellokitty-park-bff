package com.example.hellokitty.adminconfig.dto.mini;

import com.example.hellokitty.common.miniapp.MiniProgramAdFieldConfigView;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 小程序页面新增/更新请求。
 */
@Schema(description = "小程序页面新增/更新请求")
public record MiniProgramAdPageUpsertRequest(
        @Schema(description = "页面编码", example = "index")
        @NotBlank(message = "页面编码不能为空")
        String pageCode,

        @Schema(description = "页面名称", example = "首页")
        @NotBlank(message = "页面名称不能为空")
        String pageName,

        @Schema(description = "字段配置")
        MiniProgramAdFieldConfigView fieldConfig,

        @Schema(description = "排序值", example = "100")
        Integer sortOrder,

        @Schema(description = "状态", example = "enabled")
        String status,

        @Schema(description = "说明")
        String description,

        @Schema(description = "更新人")
        String updatedBy
) {
}
