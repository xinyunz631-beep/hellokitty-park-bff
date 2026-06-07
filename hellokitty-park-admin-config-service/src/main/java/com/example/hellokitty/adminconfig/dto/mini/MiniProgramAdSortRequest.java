package com.example.hellokitty.adminconfig.dto.mini;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * 小程序广告排序请求。
 */
@Schema(description = "小程序广告排序请求")
public record MiniProgramAdSortRequest(
        @Schema(description = "页面 ID，前端字段")
        String pageId,

        @Schema(description = "页面编码，兼容旧调用", example = "index")
        String pageCode,

        @Schema(description = "资源位 ID，前端字段")
        String slotId,

        @Schema(description = "资源位编码，兼容旧调用", example = "index_top_banner")
        String slotCode,

        @Schema(description = "广告 ID 列表，前端字段，按拖拽后的展示顺序传入")
        List<String> orderedIds,

        @Schema(description = "广告编号列表，兼容旧调用")
        List<String> adNos,

        @Schema(description = "更新人")
        String updatedBy
) {
}
