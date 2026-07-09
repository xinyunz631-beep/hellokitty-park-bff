package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.auth.AdminConsoleTokenResponse;
import com.example.hellokitty.adminconfig.auth.VerifierLoginRequest;
import com.example.hellokitty.adminconfig.service.AdminConsoleAuthService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 商米核销应用认证接口。
 */
@Tag(name = "核销应用认证", description = "商米核销应用账号密码登录")
@RestController
@RequestMapping("/api/admin-config/verifier/auth")
public class VerifierAuthController {

    private static final Logger log = LoggerFactory.getLogger(VerifierAuthController.class);

    private final AdminConsoleAuthService authService;

    public VerifierAuthController(AdminConsoleAuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @Operation(summary = "核销应用登录", description = "使用后台账号和密码换取核销应用 accessToken。")
    @SecurityRequirements
    @RateLimited(resource = "admin-config-verifier-login")
    public ApiResponse<AdminConsoleTokenResponse> login(@Valid @RequestBody VerifierLoginRequest request) {
        log.info("admin.verifier.auth.login username={}", request.username());
        return ApiResponse.ok(authService.loginVerifier(request));
    }
}
