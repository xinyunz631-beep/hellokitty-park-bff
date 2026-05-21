package com.example.hellokitty.bff.client;

import java.util.Map;

/**
 * BFF 调用后台配置服务时使用的远程响应模型。
 */
public record AdminConfigSnapshot(String module, Map<String, String> settings) {
}
