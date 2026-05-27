package com.example.hellokitty.adminconfig.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.time.OffsetDateTime;

/**
 * 购票列表保存请求。
 */
@Schema(description = "购票列表保存请求")
public record PurchaseMenuUpsertRequest(
        @Schema(description = "菜单编号", example = "MENU_TICKET_ADULT_1DAY")
        @NotBlank(message = "菜单编号不能为空")
        String menuNo,

        @Schema(description = "场景类型", example = "TICKET")
        @NotBlank(message = "场景类型不能为空")
        String sceneType,

        @Schema(description = "菜单名称", example = "单日成人票")
        @NotBlank(message = "菜单名称不能为空")
        String menuName,

        @Schema(description = "副标题", example = "一票畅玩 HelloKitty 乐园")
        String subtitle,

        @Schema(description = "图片地址", example = "https://hellokitty-uat.yoursite.xin/ng/2f87c96ee684f066feab967a35f2ef9a.jpg")
        String imageUrl,

        @Schema(description = "跳转类型", example = "PAGE")
        @NotBlank(message = "跳转类型不能为空")
        String linkType,

        @Schema(description = "跳转目标", example = "/pages/ticket/detail?menuNo=MENU_TICKET_ADULT_1DAY")
        @NotBlank(message = "跳转目标不能为空")
        String linkTarget,

        @Schema(description = "售价，单位分", example = "9800")
        Long priceCent,

        @Schema(description = "原价，单位分", example = "12800")
        Long originalPriceCent,

        @Schema(description = "角标文案", example = "早鸟")
        String badgeText,

        @Schema(description = "排序值，越大越靠前", example = "100")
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

        @Schema(description = "操作人", example = "admin")
        String updatedBy
) {
}
