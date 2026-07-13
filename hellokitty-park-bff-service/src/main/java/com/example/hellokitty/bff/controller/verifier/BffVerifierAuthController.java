package com.example.hellokitty.bff.controller.verifier;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.verifier.BffVerifierLoginRequest;
import com.example.hellokitty.bff.verifier.BffVerifierTokenResponse;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

/**
 * 商米核销应用 BFF 认证入口，代理 admin-config 登录。
 */
@Tag(name = "BFF 商米核销认证", description = "商米核销应用账号密码登录")
@RestController
@RequestMapping("/api/bff/verifier/auth")
public class BffVerifierAuthController {

    private static final Logger log = LoggerFactory.getLogger(BffVerifierAuthController.class);

    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private final AdminConfigClient adminConfigClient;

    private final ObjectMapper objectMapper;

    public BffVerifierAuthController(AdminConfigClient adminConfigClient, ObjectMapper objectMapper) {
        this.adminConfigClient = adminConfigClient;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/login")
    @Operation(summary = "核销应用登录", description = "使用后台核销员账号和密码换取 accessToken，后续核销接口需携带 Bearer Token。")
    @SecurityRequirements
    @RateLimited(resource = "bff-verifier-login")
    public ApiResponse<BffVerifierTokenResponse> login(@Valid @RequestBody BffVerifierLoginRequest request) {
        log.info("bff.verifier.auth.login username={}", request.username());
        try {
            return adminConfigClient.verifierLogin(request);
        } catch (RuntimeException exception) {
            FeignException feignException = findFeignException(exception);
            if (feignException == null) {
                throw exception;
            }
            return upstreamFailure(feignException, "BFF_VERIFIER_LOGIN_FAILED", "核销登录服务暂不可用");
        }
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

    private <T> ApiResponse<T> upstreamFailure(FeignException exception, String fallbackCode, String fallbackMessage) {
        String body = exception.contentUTF8();
        if (!StringUtils.hasText(body)) {
            return ApiResponse.failure(fallbackCode, fallbackMessage);
        }
        try {
            Map<String, Object> response = objectMapper.readValue(body, JSON_MAP_TYPE);
            String code = firstText(asString(response.get("code")), fallbackCode);
            String message = firstText(asString(response.get("message")), fallbackMessage);
            return ApiResponse.failure(code, message);
        } catch (JacksonException parseException) {
            return ApiResponse.failure(fallbackCode, fallbackMessage);
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return "";
    }
}
