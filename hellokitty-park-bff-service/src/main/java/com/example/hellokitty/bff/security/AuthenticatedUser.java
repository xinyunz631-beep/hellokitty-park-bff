package com.example.hellokitty.bff.security;

import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;

import java.time.Instant;

/**
 * BFF 鉴权通过后的当前用户。
 *
 * @param subject        BFF 内部随机会话标识
 * @param platform       小程序渠道
 * @param externalUserId 服务端登录态中的微信 openId 或支付宝 userId，不写入 JWT payload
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
