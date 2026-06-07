package com.example.hellokitty.adminconfig.dto.mini;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 小程序广告状态更新请求。
 */
@Schema(description = "小程序广告状态更新请求")
public record MiniProgramAdStatusUpdateRequest(
        @Schema(description = "状态", example = "enabled")
        @NotBlank(message = "状态不能为空")
        String status,

        @Schema(description = "更新人")
        String updatedBy
) {
}
