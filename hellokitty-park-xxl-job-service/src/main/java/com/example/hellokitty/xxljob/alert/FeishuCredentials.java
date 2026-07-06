package com.example.hellokitty.xxljob.alert;

/**
 * 飞书告警发送凭证。
 */
public record FeishuCredentials(
        String appId,
        String appSecret,
        String receiveId,
        String receiveIdType
) {
}
