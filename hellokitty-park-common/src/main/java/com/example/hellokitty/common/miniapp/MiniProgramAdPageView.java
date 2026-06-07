package com.example.hellokitty.common.miniapp;

/**
 * 小程序页配置视图。
 */
public record MiniProgramAdPageView(
        String pageCode,
        String pageName,
        String status,
        int sortOrder,
        MiniProgramAdFieldConfigView fieldConfig,
        String createdBy,
        String updatedBy,
        String description,
        String createdAt,
        String updatedAt
) {
}
