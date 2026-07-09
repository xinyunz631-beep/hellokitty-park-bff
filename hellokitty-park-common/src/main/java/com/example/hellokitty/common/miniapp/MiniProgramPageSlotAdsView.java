package com.example.hellokitty.common.miniapp;

import java.util.List;

/**
 * 小程序页面资源位聚合视图。
 */
public record MiniProgramPageSlotAdsView(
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
        List<MiniProgramAdView> ads
) {
}
