package com.example.hellokitty.xxljob.alert;

import java.util.Map;

/**
 * 飞书卡片发送客户端。
 */
public interface FeishuAlertClient {

    void sendCard(FeishuCredentials credentials, Map<String, Object> card);
}
