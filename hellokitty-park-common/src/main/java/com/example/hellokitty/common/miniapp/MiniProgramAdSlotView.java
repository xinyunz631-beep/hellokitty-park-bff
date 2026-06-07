package com.example.hellokitty.common.miniapp;

/**
 * 小程序广告资源位视图。
 */
public record MiniProgramAdSlotView(
        String slotNo,
        String pageCode,
        String slotCode,
        String slotName,
        String status,
        int sortOrder,
        String description,
        String createdAt,
        String updatedAt
) {
}
