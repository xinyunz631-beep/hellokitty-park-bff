package com.example.hellokitty.bff.controller.auth;

import com.example.hellokitty.bff.auth.AuthTokenResponse;
import com.example.hellokitty.bff.auth.LogoutRequest;
import com.example.hellokitty.bff.auth.MiniProgramLoginRequest;
import com.example.hellokitty.bff.auth.TokenRefreshRequest;
import com.example.hellokitty.bff.service.auth.MiniProgramAuthService;

import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序登录认证接口。
 */
@Tag(name = "小程序认证接口", description = "微信、支付宝小程序登录和令牌刷新")
@RestController
@RequestMapping("/api/bff/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final MiniProgramAuthService authService;

    public AuthController(MiniProgramAuthService authService) {
        this.authService = authService;
    }

    /**
     * 小程序 code 登录，换取 BFF 自有 JWT。
     */
    @PostMapping("/mini-program/login")
    @Operation(summary = "小程序登录", description = "微信使用 wx.login 的 code，支付宝使用 my.getAuthCode 的 authCode。")
    @SecurityRequirements
    public ApiResponse<AuthTokenResponse> login(@Valid @RequestBody MiniProgramLoginRequest request) {
        log.info("bff.auth.login platform={} appId={}", request.platform(), request.appId());
        return ApiResponse.ok(authService.login(request));
    }

    /**
     * 刷新 accessToken，同时轮换 refreshToken 和接口签名密钥。
     */
    @PostMapping("/refresh")
    @Operation(summary = "刷新登录令牌", description = "使用 refreshToken 换取新的 accessToken、refreshToken 和 signSecret。")
    @SecurityRequirements
    public ApiResponse<AuthTokenResponse> refresh(@Valid @RequestBody TokenRefreshRequest request) {
        log.info("bff.auth.refresh");
        return ApiResponse.ok(authService.refresh(request));
    }

    /**
     * 登出当前登录态。
     */
    @PostMapping("/logout")
    @Operation(summary = "登出", description = "当前 accessToken 会立即失效，可选同时失效 refreshToken。")
    public ApiResponse<Void> logout(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody(required = false) LogoutRequest request
    ) {
        log.info("bff.auth.logout platform={} appId={}", user.platform(), user.appId());
        authService.logout(user, request);
        return ApiResponse.ok(null);
    }
}
