package com.example.hellokitty.bff.security;

import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;

import java.time.Instant;

/**
 * BFF 鉴权通过后的当前用户。
 *
 * @param subject        BFF 内部用户标识
 * @param platform       小程序渠道
 * @param externalUserId 微信 openId 或支付宝 userId
 * @param appId          小程序 appId
 * @param tokenId        本次 accessToken 的唯一编号
 * @param expiresAt      accessToken 过期时间
 */
public record AuthenticatedUser(
        String subject,
        MiniProgramPlatform platform,
        String externalUserId,
        String appId,
        String tokenId,
        Instant expiresAt
) {
}
