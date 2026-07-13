package com.example.hellokitty.thirdparty.service.pos;

import com.example.hellokitty.common.error.BizException;
import feign.FeignException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

/**
 * 将会员服务的 Feign 业务错误还原为 POS 兼容接口可识别的业务异常。
 */
@Component
public class PosMemberClientExceptionTranslator {

    private final ObjectMapper objectMapper;

    public PosMemberClientExceptionTranslator(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public RuntimeException translate(RuntimeException exception) {
        FeignException feignException = findFeignException(exception);
        if (feignException == null || !StringUtils.hasText(feignException.contentUTF8())) {
            return exception;
        }
        try {
            Map<?, ?> payload = objectMapper.readValue(feignException.contentUTF8(), Map.class);
            String code = text(payload.get("code"));
            String message = text(payload.get("message"));
            if (StringUtils.hasText(code) && StringUtils.hasText(message)) {
                return new BizException(code, message);
            }
        } catch (RuntimeException ignored) {
            // 供应方错误体无法解析时保留原异常，避免用不完整信息覆盖真实故障。
        }
        return exception;
    }

    private FeignException findFeignException(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof FeignException feignException) {
                return feignException;
            }
            current = current.getCause();
        }
        return null;
    }

    private String text(Object value) {
        return value == null ? null : String.valueOf(value).trim();
    }
}
