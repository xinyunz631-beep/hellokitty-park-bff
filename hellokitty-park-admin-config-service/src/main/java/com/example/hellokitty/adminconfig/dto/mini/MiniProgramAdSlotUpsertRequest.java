package com.example.hellokitty.adminconfig.dto.mini;

import com.example.hellokitty.common.miniapp.MiniProgramAdFieldConfigView;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 小程序资源位新增/更新请求。
 */
@Schema(description = "小程序资源位新增/更新请求")
public record MiniProgramAdSlotUpsertRequest(
        @Schema(description = "页面 ID，前端使用 page.id")
        String pageId,

        @Schema(description = "页面编码，兼容旧调用", example = "index")
        String pageCode,

        @Schema(description = "资源位编码", example = "index_top_banner")
        @NotBlank(message = "资源位编码不能为空")
        String slotCode,

        @Schema(description = "资源位名称", example = "顶部 Banner")
        @NotBlank(message = "资源位名称不能为空")
        String slotName,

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
