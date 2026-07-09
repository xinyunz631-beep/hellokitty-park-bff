package com.example.hellokitty.common.miniapp;

import java.util.List;

/**
 * 小程序页面聚合响应。
 */
public record MiniProgramAdPageAdsResponse(
        MiniProgramAdPageView page,
        List<MiniProgramPageSlotAdsView> slots
) {
}
