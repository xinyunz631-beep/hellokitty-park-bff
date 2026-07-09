package com.example.hellokitty.common.miniapp;

/**
 * 小程序广告资源位视图。
 */
public record MiniProgramAdSlotView(
        String id,
        String slotNo,
        String slotCode,
        String slotName,
        String pageId,
        String pageCode,
        String pageName,
        String status,
        int sortOrder,
        MiniProgramAdFieldConfigView fieldConfig,
        String operator,
        String description,
        String createdAt,
        String updatedAt
) {
}
