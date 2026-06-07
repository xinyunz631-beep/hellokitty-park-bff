package com.example.hellokitty.adminconfig.dto.mini;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 小程序广告新增/更新请求。
 */
@Schema(description = "小程序广告新增/更新请求")
public record MiniProgramAdUpsertRequest(
        @Schema(description = "广告编号，新增时可为空", example = "MP_AD_index_index_banner_001")
        String adNo,

        @Schema(description = "页面编码", example = "index")
        @NotBlank(message = "页面编码不能为空")
        String pageCode,

        @Schema(description = "资源位编码", example = "index_banner")
        @NotBlank(message = "资源位编码不能为空")
        String slotCode,

        @Schema(description = "标题", example = "周末活动")
        @NotBlank(message = "标题不能为空")
        String title,

        @Schema(description = "副标题", example = "新品上新")
        String subtitle,

        @Schema(description = "文案", example = "点击查看活动")
        String content,

        @Schema(description = "富文本", example = "<p>欢迎参观</p>")
        String richText,

        @Schema(description = "主图", example = "https://example.com/banner.jpg")
        String imageUrl,

        @Schema(description = "移动端图", example = "https://example.com/banner-m.jpg")
        String mobileImageUrl,

        @Schema(description = "跳转类型", example = "currentMiniProgram")
        @NotBlank(message = "跳转类型不能为空")
        String jumpType,

        @Schema(description = "跳转目标", example = "/pages/promo/index")
        String jumpTarget,

        @Schema(description = "跳转小程序 AppId", example = "wx8888888888888888")
        String jumpMiniProgramAppId,

        @Schema(description = "排序值", example = "100")
        Integer sortOrder,

        @Schema(description = "状态", example = "enabled")
        String status,

        @Schema(description = "生效开始时间", example = "2026-06-07 00:00:00")
        String effectiveAt,

        @Schema(description = "生效结束时间", example = "2026-12-31 23:59:59")
        String expiredAt,

        @Schema(description = "说明")
        String description,

        @Schema(description = "更新人")
        String updatedBy
) {
}
