package com.example.hellokitty.common.miniapp;

/**
 * 小程序广告内容视图。
 */
public record MiniProgramAdView(
        String adNo,
        String pageCode,
        String slotCode,
        String title,
        String subtitle,
        String content,
        String richText,
        String imageUrl,
        String mobileImageUrl,
        String jumpType,
        String jumpTarget,
        String jumpMiniProgramAppId,
        String status,
        int sortOrder,
        String effectiveAt,
        String expiredAt,
        String description,
        String createdAt,
        String updatedAt
) {
}
