package com.example.hellokitty.adminconfig.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.time.OffsetDateTime;

/**
 * CMS 资源位保存请求。
 */
@Schema(description = "CMS 资源位保存请求")
public record CmsResourceSlotUpsertRequest(
        @Schema(description = "场景类型", example = "TICKET")
        @NotBlank(message = "场景类型不能为空")
        String sceneType,

        @Schema(description = "页面编码", example = "PURCHASE_HOME")
        @NotBlank(message = "页面编码不能为空")
        String pageCode,

        @Schema(description = "资源位编码", example = "PURCHASE_BANNER_01")
        @NotBlank(message = "资源位编码不能为空")
        String slotCode,

        @Schema(description = "资源位名称", example = "购票页首屏 Banner")
        @NotBlank(message = "资源位名称不能为空")
        String slotName,

        @Schema(description = "图片地址", example = "https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg")
        @NotBlank(message = "图片地址不能为空")
        String imageUrl,

        @Schema(description = "移动端图片地址")
        String mobileImageUrl,

        @Schema(description = "跳转类型", example = "PAGE")
        @NotBlank(message = "跳转类型不能为空")
        String linkType,

        @Schema(description = "跳转目标", example = "/pages/ticket/index")
        @NotBlank(message = "跳转目标不能为空")
        String linkTarget,

        @Schema(description = "排序值", example = "100")
        Integer sortOrder,

        @Schema(description = "状态", example = "ENABLED")
        String status,

        @Schema(description = "节假日是否可用", example = "true")
        Boolean holidayAvailable,

        @Schema(description = "上线时间")
        OffsetDateTime startAt,

        @Schema(description = "下线时间")
        OffsetDateTime endAt,

        @Schema(description = "说明")
        String description,

        @Schema(description = "发布人", example = "admin")
        String updatedBy
) {
}
