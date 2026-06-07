package com.example.hellokitty.adminconfig.client;

import java.util.Map;

/**
 * admin-config 使用的智游宝通用核销结果。
 */
public record ZhiyoubaoVerificationResult(
        String transactionName,
        String code,
        String description,
        String rawXml,
        Map<String, String> fields
) {

    public boolean success() {
        return "0".equals(code);
    }
}
