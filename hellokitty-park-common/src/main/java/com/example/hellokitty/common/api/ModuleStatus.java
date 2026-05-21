package com.example.hellokitty.common.api;

/**
 * BFF 展示本地业务模块状态时使用的轻量模型。
 */
public record ModuleStatus(String module, String status) {
}
