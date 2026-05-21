package com.example.hellokitty.adminconfig.dto;

import java.util.Map;

/**
 * 后台配置服务对 BFF 暴露的只读模型。
 */
public record AdminConfigSnapshot(String module, Map<String, String> settings) {
}
