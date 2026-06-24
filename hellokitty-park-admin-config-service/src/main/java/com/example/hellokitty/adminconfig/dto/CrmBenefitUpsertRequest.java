package com.example.hellokitty.adminconfig.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.time.OffsetDateTime;

/**
 * CRM 会员权益保存请求。
 */
@Schema(description = "CRM 会员权益保存请求")
public record CrmBenefitUpsertRequest(
        @Schema(description = "权益编号", example = "BENEFIT_L1_SHOPPING")
        @NotBlank(message = "权益编号不能为空")
        String benefitNo,

        @Schema(description = "等级编码", example = "L1")
        @NotBlank(message = "等级编码不能为空")
        String levelCode,

        @Schema(description = "权益类型", example = "SHOPPING")
        @NotBlank(message = "权益类型不能为空")
        String benefitType,

        @Schema(description = "权益标题", example = "购物特权")
        @NotBlank(message = "权益标题不能为空")
        String benefitTitle,

        @Schema(description = "权益摘要", example = "线上官方商城及园内商店消费享 9.8 折")
        @NotBlank(message = "权益摘要不能为空")
        String benefitSummary,

        @Schema(description = "图标地址")
        String iconUrl,

        @Schema(description = "高亮文案", example = "9.8折")
        String highlightText,

        @Schema(description = "排序值", example = "100")
        Integer sortOrder,

        @Schema(description = "状态", example = "ENABLED")
        String status,

        @Schema(description = "上线时间")
        OffsetDateTime startAt,

        @Schema(description = "下线时间")
        OffsetDateTime endAt,

        @Schema(description = "说明")
        String description,

        @Schema(description = "更新人", example = "admin")
        String updatedBy
) {
}
