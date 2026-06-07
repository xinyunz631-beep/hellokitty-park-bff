package com.example.hellokitty.adminconfig.controller;

import com.example.hellokitty.adminconfig.dto.verifier.CouponVerificationResponse;
import com.example.hellokitty.adminconfig.dto.verifier.VerifyCouponRequest;
import com.example.hellokitty.adminconfig.security.AdminConsoleUser;
import com.example.hellokitty.adminconfig.service.CouponVerificationService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商米核销应用券码核销接口。
 */
@Tag(name = "券码核销", description = "商米设备调用智游宝核销券码并查询记录")
@RestController
@RequestMapping("/api/admin-config/coupon-verifications")
public class CouponVerificationController {

    private final CouponVerificationService verificationService;

    public CouponVerificationController(CouponVerificationService verificationService) {
        this.verificationService = verificationService;
    }

    @PostMapping("/verify")
    @Operation(summary = "核销智游宝电子券", description = "扫描券码后由服务端调用智游宝核销，并持久化核销结果。")
    @RateLimited(resource = "admin-config-coupon-verify")
    public ApiResponse<CouponVerificationResponse> verify(
            @Valid @RequestBody VerifyCouponRequest request,
            @AuthenticationPrincipal AdminConsoleUser user
    ) {
        return ApiResponse.ok(verificationService.verify(request, user));
    }

    @GetMapping
    @Operation(summary = "查询核销记录", description = "分页查询当前登录核销操作员的核销记录。")
    public ApiResponse<List<CouponVerificationResponse>> records(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "100") int pageSize,
            @AuthenticationPrincipal AdminConsoleUser user
    ) {
        return ApiResponse.ok(verificationService.records(user, page, pageSize));
    }
}
