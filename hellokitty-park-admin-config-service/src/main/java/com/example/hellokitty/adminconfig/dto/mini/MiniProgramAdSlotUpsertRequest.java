package com.example.hellokitty.adminconfig.dto.mini;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 小程序资源位新增/更新请求。
 */
@Schema(description = "小程序资源位新增/更新请求")
public record MiniProgramAdSlotUpsertRequest(
        @Schema(description = "页面编码", example = "index")
        @NotBlank(message = "页面编码不能为空")
        String pageCode,

        @Schema(description = "资源位编码", example = "index_banner")
        @NotBlank(message = "资源位编码不能为空")
        String slotCode,

        @Schema(description = "资源位名称", example = "首页顶部 Banner")
        @NotBlank(message = "资源位名称不能为空")
        String slotName,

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
