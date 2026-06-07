package com.example.hellokitty.common.miniapp;

/**
 * 小程序广告内容视图。
 */
public record MiniProgramAdView(
        String id,
        String adNo,
        String adCode,
        String adName,
        String pageId,
        String pageCode,
        String pageName,
        String slotId,
        String slotCode,
        String slotName,
        String title,
        String subtitle,
        String content,
        String badgeText,
        String richText,
        String richTextHtml,
        String imageUrl,
        String mobileImageUrl,
        String backgroundImage,
        String materialImage,
        String iconImage,
        String jumpType,
        String jumpTarget,
        String jumpPath,
        String jumpMiniProgramAppId,
        String jumpAppId,
        String jumpUrl,
        String jumpCustomValue,
        String status,
        int sortOrder,
        String effectiveAt,
        String expiredAt,
        String operator,
        String description,
        String createdAt,
        String updatedAt,
        MiniProgramAdPageView page,
        MiniProgramAdSlotView slot
) {
}
