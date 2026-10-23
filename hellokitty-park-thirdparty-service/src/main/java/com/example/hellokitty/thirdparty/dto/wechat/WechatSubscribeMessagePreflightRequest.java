package com.example.hellokitty.thirdparty.dto.wechat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

/**
 * 发送前检查订阅模板配置和消息字段；不包含用户身份或发送幂等键。
 */
public record WechatSubscribeMessagePreflightRequest(
        @NotBlank String appId,
        @NotEmpty Map<String, @NotNull Map<String, String>> data
) {
}
