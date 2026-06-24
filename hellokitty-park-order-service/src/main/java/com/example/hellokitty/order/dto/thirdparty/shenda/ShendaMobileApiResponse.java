package com.example.hellokitty.order.dto.thirdparty.shenda;

import java.util.Map;
import java.util.Optional;

/**
 * 深大 mobileapi 通用响应。
 */
public record ShendaMobileApiResponse(Map<String, Object> fields) {

    public Optional<String> eventMessage() {
        return text("_EVENT_MESSAGE_");
    }

    public Optional<String> errorMessage() {
        return text("_ERROR_MESSAGE_");
    }

    public Optional<String> orderId() {
        return text("orderId");
    }

    public Optional<String> returnId() {
        return text("returnId");
    }

    public Optional<String> text(String key) {
        Object value = fields == null ? null : fields.get(key);
        return value == null ? Optional.empty() : Optional.of(String.valueOf(value));
    }
}
