package com.example.hellokitty.adminconfig.client;

import java.util.Map;
import java.util.Optional;

/**
 * 深大 mobileapi 通用响应。
 */
public record ShendaMobileApiResponse(Map<String, Object> fields) {

    public Optional<String> errorMessage() {
        return text("_ERROR_MESSAGE_");
    }

    public Optional<String> text(String key) {
        Object value = fields == null ? null : fields.get(key);
        return value == null ? Optional.empty() : Optional.of(String.valueOf(value));
    }
}
