package com.example.hellokitty.common.miniapp;

import java.util.List;

/**
 * 小程序页面资源位聚合视图。
 */
public record MiniProgramPageSlotAdsView(
        String slotNo,
        String pageCode,
        String slotCode,
        String slotName,
        String status,
        int sortOrder,
        String description,
        List<MiniProgramAdView> ads
) {
}
