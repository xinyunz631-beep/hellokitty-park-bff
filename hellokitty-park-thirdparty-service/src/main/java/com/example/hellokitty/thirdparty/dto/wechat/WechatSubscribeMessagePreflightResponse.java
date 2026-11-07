package com.example.hellokitty.thirdparty.dto.wechat;

/**
 * 订阅消息配置及 access_token 预检结果；不代表用户已授权订阅或微信发送成功。
 */
public record WechatSubscribeMessagePreflightResponse(boolean ready, String templateKey) {
}
