package com.example.hellokitty.bff.controller.verifier;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.verifier.BffCouponVerificationResponse;
import com.example.hellokitty.bff.verifier.BffVerifyCouponRequest;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商米核销 APK 的 BFF 入口。
 */
@Tag(name = "BFF 商米核销接口", description = "商米设备以设备号作为交易员调用后端真实智游宝核销链路")
@RestController
@RequestMapping("/api/bff/verifier/coupon-verifications")
public class BffCouponVerificationController {

    private static final Logger log = LoggerFactory.getLogger(BffCouponVerificationController.class);

    private final AdminConfigClient adminConfigClient;

    public BffCouponVerificationController(AdminConfigClient adminConfigClient) {
        this.adminConfigClient = adminConfigClient;
    }

    @PostMapping("/verify")
    @Operation(summary = "商米设备核销券码", description = "APK 传入券码和设备号，由后端保存核销记录并调用 thirdparty-service 转发智游宝。")
    @RateLimited(resource = "bff-verifier-coupon-verify")
    public ApiResponse<BffCouponVerificationResponse> verify(
            @Valid @RequestBody BffVerifyCouponRequest request
    ) {
        log.info("bff.verifier.coupon.verify coupon={} deviceNo={}",
                maskCoupon(request.couponCode()), request.deviceNo());
        return adminConfigClient.verifyCoupon(request);
    }

    @GetMapping
    @Operation(summary = "查询设备核销记录", description = "按商米设备号查询后端保存的核销记录。")
    public ApiResponse<List<BffCouponVerificationResponse>> records(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "100") int pageSize,
            @RequestParam String deviceNo
    ) {
        log.info("bff.verifier.coupon.records deviceNo={} page={} pageSize={}", deviceNo, page, pageSize);
        return adminConfigClient.couponVerificationRecords(page, pageSize, deviceNo);
    }

    private String maskCoupon(String couponCode) {
        if (couponCode == null || couponCode.length() <= 6) {
            return "***";
        }
        return couponCode.substring(0, 3) + "***" + couponCode.substring(couponCode.length() - 3);
    }
}
