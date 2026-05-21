package com.example.hellokitty.bff.miniprogram;

/**
 * 小程序官方登录接口换回来的用户身份。
 *
 * @param platform       小程序渠道
 * @param appId          小程序 appId
 * @param externalUserId 微信 openId 或支付宝 userId
 * @param unionId        多应用统一身份，没有时为空
 * @param sessionKey     微信 session_key，支付宝没有该字段
 */
public record MiniProgramIdentity(
        MiniProgramPlatform platform,
        String appId,
        String externalUserId,
        String unionId,
        String sessionKey
) {
}
