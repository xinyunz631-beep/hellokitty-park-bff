package com.example.hellokitty.order.runtime.controller;

import com.example.hellokitty.order.runtime.verifier.CouponVerificationResponse;
import com.example.hellokitty.order.runtime.verifier.VerifyCouponRequest;
import com.example.hellokitty.order.runtime.verifier.CouponRuntimeVerificationService;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
@Tag(name = "券码核销", description = "商米设备核销 CRM 券码、上报深大券订单并查询记录")
@RestController
@RequestMapping("/api/order/runtime/verifier/coupon-verifications")
public class CouponVerificationRuntimeController {

    private final CouponRuntimeVerificationService verificationRuntimeService;

    public CouponVerificationRuntimeController(CouponRuntimeVerificationService verificationRuntimeService) {
        this.verificationRuntimeService = verificationRuntimeService;
    }

    @PostMapping("/verify")
    @Operation(summary = "核销 CRM 券", description = "扫描券码后由服务端核销本地 CRM 券，并按实际抵扣金额上报深大券订单。")
    @RateLimited(resource = "order-runtime-coupon-verify")
    public ApiResponse<CouponVerificationResponse> verify(
            @Valid @RequestBody VerifyCouponRequest request
    ) {
        return ApiResponse.ok(verificationRuntimeService.verify(request));
    }

    @GetMapping
    @Operation(summary = "查询核销记录", description = "分页查询指定设备号的核销记录。")
    public ApiResponse<List<CouponVerificationResponse>> records(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "100") int pageSize,
            @RequestParam(required = false) String deviceNo
    ) {
        return ApiResponse.ok(verificationRuntimeService.records(deviceNo, page, pageSize));
    }
}
