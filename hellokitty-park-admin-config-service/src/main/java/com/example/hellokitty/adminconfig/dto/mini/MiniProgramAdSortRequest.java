package com.example.hellokitty.adminconfig.dto.mini;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/**
 * 小程序广告排序请求。
 */
@Schema(description = "小程序广告排序请求")
public record MiniProgramAdSortRequest(
        @Schema(description = "页面编码", example = "index")
        @NotBlank(message = "页面编码不能为空")
        String pageCode,

        @Schema(description = "资源位编码", example = "index_banner")
        @NotBlank(message = "资源位编码不能为空")
        String slotCode,

        @Schema(description = "广告编号列表，按前端拖拽后的展示顺序传入")
        @NotEmpty(message = "广告编号列表不能为空")
        List<String> adNos,

        @Schema(description = "更新人")
        String updatedBy
) {
}
