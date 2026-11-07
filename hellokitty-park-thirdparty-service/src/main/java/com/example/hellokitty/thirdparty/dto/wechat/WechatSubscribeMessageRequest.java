package com.example.hellokitty.thirdparty.dto.wechat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * 向已授权的微信小程序用户发送一条订阅消息。
 *
 * @param appId 小程序 AppID，仅用于匹配第三方服务内的已配置凭证
 * @param openId 小程序用户 OpenID
 * @param data 微信模板字段名到字段值对象的映射，字段名必须命中 Nacos 模板 allowlist
 * @param page 可选的小程序内跳转路径；为空时使用模板配置
 * @param miniprogramState 可选的小程序环境；为空时使用模板配置
 * @param lang 可选的消息语言；为空时使用模板配置
 * @param idempotencyKey 防止同一业务消息被重复发送的幂等键
 */
public record WechatSubscribeMessageRequest(
        @NotBlank String appId,
        @NotBlank String openId,
        @NotEmpty Map<String, @NotNull Map<String, String>> data,
        String page,
        String miniprogramState,
        String lang,
        @NotBlank @Size(max = 160) String idempotencyKey
) {
}
