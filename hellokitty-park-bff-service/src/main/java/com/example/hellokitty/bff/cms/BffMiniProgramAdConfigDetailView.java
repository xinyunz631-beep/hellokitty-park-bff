package com.example.hellokitty.bff.cms;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;

/**
 * 面向小程序广告详情的配置视图。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record BffMiniProgramAdConfigDetailView(
        String id,
        String adNo,
        String slotCode,
        String slotName,
        String adName,
        String title,
        String subTitle,
        String subtitle,
        String content,
        String badgeText,
        String imageUrl,
        List<String> imageUrls,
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
        Map<String, Object> jumpParams,
        String detailAdNo,
        Integer sortOrder,
        String richText,
        String richTextHtml,
        Map<String, Object> extraPayload
) {
}
