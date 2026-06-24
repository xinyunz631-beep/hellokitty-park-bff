package com.example.hellokitty.common.miniapp;

import java.util.List;

/**
 * 小程序广告字段配置。
 */
public record MiniProgramAdFieldConfigView(
        List<String> enabledFields,
        Object imageRules
) {
}
