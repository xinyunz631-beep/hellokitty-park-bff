package com.example.hellokitty.adminconfig.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.time.OffsetDateTime;

/**
 * CRM 会员功能入口配置保存请求。
 */
@Schema(description = "CRM 会员功能入口配置保存请求")
public record CrmEntryConfigItemUpsertRequest(
        @Schema(description = "配置编号", example = "MALL_OFFICIAL")
        @NotBlank(message = "配置编号不能为空")
        String itemNo,

        @Schema(description = "配置类型", example = "MALL")
        @NotBlank(message = "配置类型不能为空")
        String itemType,

        @Schema(description = "配置名称", example = "官方商城")
        @NotBlank(message = "配置名称不能为空")
        String itemName,

        @Schema(description = "副标题")
        String subtitle,

        @Schema(description = "图片地址")
        String imageUrl,

        @Schema(description = "跳转类型", example = "PAGE")
        String linkType,

        @Schema(description = "跳转目标", example = "/pages/mall/index")
        String linkTarget,

        @Schema(description = "价格，单位分")
        Long priceCent,

        @Schema(description = "原价，单位分")
        Long originalPriceCent,

        @Schema(description = "兑换成长值/K 币")
        Integer pointsCost,

        @Schema(description = "总库存")
        Integer stockTotal,

        @Schema(description = "可用库存")
        Integer stockAvailable,

        @Schema(description = "角标文案")
        String badgeText,

        @Schema(description = "标签文案")
        String tagText,

        @Schema(description = "排序值", example = "100")
        Integer sortOrder,

        @Schema(description = "状态", example = "ENABLED")
        String status,

        @Schema(description = "上线时间")
        OffsetDateTime startAt,

        @Schema(description = "下线时间")
        OffsetDateTime endAt,

        @Schema(description = "扩展 JSON 字符串")
        String extraPayload,

        @Schema(description = "说明")
        String description,

        @Schema(description = "更新人", example = "admin")
        String updatedBy
) {
}
