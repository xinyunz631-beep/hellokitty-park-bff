package com.example.hellokitty.order.runtime.controller;

import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import com.example.hellokitty.order.runtime.verifier.VerifierAuthService;
import com.example.hellokitty.order.runtime.verifier.VerifierLoginRequest;
import com.example.hellokitty.order.runtime.verifier.VerifierSessionView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商米核销应用运行时认证接口。
 */
@Tag(name = "核销应用认证", description = "商米核销应用账号密码认证")
@RestController
@RequestMapping("/api/order/runtime/verifier/auth")
public class VerifierAuthRuntimeController {

    private final VerifierAuthService authService;

    public VerifierAuthRuntimeController(VerifierAuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "核销应用登录认证", description = "校验核销操作员账号、密码和角色并返回运行时会话。")
    @RateLimited(resource = "order-runtime-verifier-login")
    public ApiResponse<VerifierSessionView> login(@Valid @RequestBody VerifierLoginRequest request) {
        return ApiResponse.ok(authService.login(request));
    }
}
