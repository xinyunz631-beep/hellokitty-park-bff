package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.auth.AdminConsoleCaptchaResponse;
import com.example.hellokitty.adminconfig.auth.AdminConsoleLoginRequest;
import com.example.hellokitty.adminconfig.auth.AdminConsoleLogoutRequest;
import com.example.hellokitty.adminconfig.auth.AdminConsolePasswordChangeRequest;
import com.example.hellokitty.adminconfig.auth.AdminConsoleProfileUpdateRequest;
import com.example.hellokitty.adminconfig.auth.AdminConsoleRefreshRequest;
import com.example.hellokitty.adminconfig.auth.AdminConsoleTokenResponse;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountPermissionView;
import com.example.hellokitty.adminconfig.dto.access.AdminAccessAccountView;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.AdminConsoleAuthService;
import com.example.hellokitty.adminconfig.service.AdminConsoleCaptchaService;
import com.example.hellokitty.common.api.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理后台认证接口。
 */
@Tag(name = "管理后台认证接口", description = "控制台登录、刷新令牌、登出和当前用户信息")
@RestController
@RequestMapping("/api/admin-config/auth")
public class AdminConsoleAuthController {

    private static final Logger log = LoggerFactory.getLogger(AdminConsoleAuthController.class);

    private final AdminConsoleAuthService authService;

    private final AdminConsoleCaptchaService captchaService;

    public AdminConsoleAuthController(AdminConsoleAuthService authService, AdminConsoleCaptchaService captchaService) {
        this.authService = authService;
        this.captchaService = captchaService;
    }

    @GetMapping("/captcha")
    @Operation(summary = "获取管理后台图形验证码", description = "登录前调用，返回 captchaKey 和 PNG Base64 图片。")
    @SecurityRequirements
    public ApiResponse<AdminConsoleCaptchaResponse> captcha() {
        log.info("admin.auth.captcha");
        return ApiResponse.ok(captchaService.generate());
    }

    @PostMapping("/login")
    @Operation(summary = "管理后台登录", description = "使用后台账号、密码和图形验证码换取控制台 accessToken 和 refreshToken。")
    @SecurityRequirements
    public ApiResponse<AdminConsoleTokenResponse> login(
            @Valid @RequestBody AdminConsoleLoginRequest request,
            HttpServletRequest servletRequest
    ) {
        log.info("admin.auth.login username={}", request.username());
        return ApiResponse.ok(authService.login(request, servletRequest));
    }

    @PostMapping("/refresh")
    @Operation(summary = "刷新控制台登录令牌", description = "使用 refreshToken 轮换新的 accessToken 和 refreshToken。")
    @SecurityRequirements
    public ApiResponse<AdminConsoleTokenResponse> refresh(@Valid @RequestBody AdminConsoleRefreshRequest request) {
        log.info("admin.auth.refresh");
        return ApiResponse.ok(authService.refresh(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "管理后台登出", description = "当前 accessToken 会立即失效，可选同时失效 refreshToken。")
    public ApiResponse<Void> logout(
            @AuthenticationPrincipal AdminConsoleUser user,
            @RequestBody(required = false) AdminConsoleLogoutRequest request
    ) {
        log.info("admin.auth.logout username={}", user.username());
        authService.logout(user, request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/me")
    @Operation(summary = "查询当前后台账号", description = "返回当前登录账号、角色和权限资源。")
    public ApiResponse<AdminAccessAccountPermissionView> me(@AuthenticationPrincipal AdminConsoleUser user) {
        log.info("admin.auth.me username={}", user.username());
        return ApiResponse.ok(authService.me(user));
    }

    @PostMapping("/password/change")
    @Operation(summary = "当前账号修改密码", description = "当前登录后台账号校验原密码后修改本人密码。")
    public ApiResponse<Void> changePassword(
            @AuthenticationPrincipal AdminConsoleUser user,
            @Valid @RequestBody AdminConsolePasswordChangeRequest request
    ) {
        log.info("admin.auth.password.change username={}", user.username());
        authService.changePassword(user, request);
        return ApiResponse.ok(null);
    }

    @PutMapping("/me/profile")
    @Operation(summary = "更新当前账号资料", description = "当前登录后台账号更新展示名称、手机号和邮箱。")
    public ApiResponse<AdminAccessAccountView> updateProfile(
            @AuthenticationPrincipal AdminConsoleUser user,
            @Valid @RequestBody AdminConsoleProfileUpdateRequest request
    ) {
        log.info("admin.auth.me.profile.update username={}", user.username());
        return ApiResponse.ok(authService.updateProfile(user, request));
    }
}
