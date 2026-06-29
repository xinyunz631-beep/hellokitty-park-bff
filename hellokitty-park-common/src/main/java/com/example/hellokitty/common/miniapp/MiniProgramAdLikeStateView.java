package com.example.hellokitty.common.miniapp;

/**
 * 小程序广告喜欢状态。
 */
public record MiniProgramAdLikeStateView(
        String adId,
        String adNo,
        boolean liked,
        int likeCount
) {
}
