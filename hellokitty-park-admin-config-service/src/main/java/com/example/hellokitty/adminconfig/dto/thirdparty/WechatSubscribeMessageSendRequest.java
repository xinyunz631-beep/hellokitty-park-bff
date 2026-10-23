package com.example.hellokitty.adminconfig.dto.thirdparty;

import java.util.Map;

/**
 * admin-config 到 thirdparty-service 的内部订阅消息请求。
 */
public record WechatSubscribeMessageSendRequest(
        String appId,
        String openId,
        Map<String, Map<String, String>> data,
        String page,
        String miniprogramState,
        String lang,
        String idempotencyKey
) {
}
