package com.example.hellokitty.adminconfig.dto.thirdparty;

import java.util.Map;

/**
 * 检查订阅消息模板配置和字段，不执行真实消息发送。
 */
public record WechatSubscribeMessagePreflightRequest(
        String appId,
        Map<String, Map<String, String>> data
) {
}
