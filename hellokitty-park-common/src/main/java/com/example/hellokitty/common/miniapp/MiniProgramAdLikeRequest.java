package com.example.hellokitty.common.miniapp;

/**
 * 小程序广告喜欢状态变更请求。
 */
public record MiniProgramAdLikeRequest(
        String userKey,
        Boolean liked
) {
}
