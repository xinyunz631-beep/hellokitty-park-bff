package com.example.hellokitty.adminconfig.dto.mini;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 小程序广告新增/更新请求。
 */
@Schema(description = "小程序广告新增/更新请求")
public record MiniProgramAdUpsertRequest(
        @Schema(description = "广告编号，兼容旧调用", example = "MP_AD_index_index_banner_001")
        String adNo,

        @Schema(description = "广告编码，前端兼容字段", example = "AD-INDEX-BANNER-SUMMER")
        String adCode,

        @NotBlank(message = "adName 不能为空")
        @Schema(description = "广告名称，运营管理必填，与展示标题独立")
        String adName,

        @Schema(description = "页面编码，兼容旧调用", example = "index")
        String pageCode,

        @Schema(description = "资源位 ID，前端使用 slot.id")
        String slotId,

        @Schema(description = "资源位编码，兼容旧调用", example = "index_top_banner")
        String slotCode,

        @Schema(description = "展示标题，可为空", example = "周末活动")
        String title,

        @Schema(description = "副标题", example = "新品上新")
        String subtitle,

        @Schema(description = "文案，兼容旧调用", example = "点击查看活动")
        String content,

        @Schema(description = "角标，前端字段，后端映射到 content 兜底")
        String badgeText,

        @Schema(description = "富文本，兼容旧调用", example = "<p>欢迎参观</p>")
        String richText,

        @Schema(description = "富文本，前端字段", example = "<p>欢迎参观</p>")
        String richTextHtml,

        @Schema(description = "主图，兼容旧调用", example = "https://example.com/banner.jpg")
        String imageUrl,

        @Schema(description = "移动端图，兼容旧调用", example = "https://example.com/banner-m.jpg")
        String mobileImageUrl,

        @Schema(description = "背景图，前端字段")
        String backgroundImage,

        @Schema(description = "内容图，前端字段")
        String materialImage,

        @Schema(description = "图标，前端字段")
        String iconImage,

        @Schema(description = "跳转类型", example = "currentMiniProgram")
        String jumpType,

        @Schema(description = "跳转目标，兼容旧调用", example = "/pages/promo/index")
        String jumpTarget,

        @Schema(description = "小程序路径，前端字段", example = "/pages/promo/index")
        String jumpPath,

        @Schema(description = "跳转小程序 AppId，兼容旧调用", example = "wx8888888888888888")
        String jumpMiniProgramAppId,

        @Schema(description = "跳转小程序 AppId，前端字段", example = "wx8888888888888888")
        String jumpAppId,

        @Schema(description = "H5 链接，前端字段")
        String jumpUrl,

        @Schema(description = "自定义跳转参数，前端字段")
        String jumpCustomValue,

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
