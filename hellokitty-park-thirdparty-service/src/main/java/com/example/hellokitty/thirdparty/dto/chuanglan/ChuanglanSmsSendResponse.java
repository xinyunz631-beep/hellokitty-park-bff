package com.example.hellokitty.thirdparty.dto.chuanglan;

import java.util.Map;
import java.util.Optional;

/**
 * 创蓝短信提交响应。
 */
public record ChuanglanSmsSendResponse(Map<String, Object> fields) {

    public boolean submittedSuccess() {
        return "000000".equals(code()) || "0".equals(code());
    }

    public String code() {
        return text("code").orElse("");
    }

    public String errorMsg() {
        return text("errorMsg").orElse("");
    }

    public String msgId() {
        return text("msgId").orElse("");
    }

    public Optional<String> text(String key) {
        Object value = fields == null ? null : fields.get(key);
        return value == null ? Optional.empty() : Optional.of(String.valueOf(value));
    }
}
