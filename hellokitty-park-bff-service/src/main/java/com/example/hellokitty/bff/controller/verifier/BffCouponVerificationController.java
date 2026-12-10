package com.example.hellokitty.bff.controller.verifier;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.security.AuthenticatedVerifier;
import com.example.hellokitty.bff.verifier.BffCouponVerificationResponse;
import com.example.hellokitty.bff.verifier.BffVerifyCouponRequest;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

/**
 * 商米核销 APK 的 BFF 入口。
 */
@Tag(name = "BFF 商米核销接口", description = "商米设备以设备号作为交易员调用后端真实智游宝核销链路")
@RestController
@RequestMapping("/api/bff/verifier/coupon-verifications")
public class BffCouponVerificationController {

    private static final Logger log = LoggerFactory.getLogger(BffCouponVerificationController.class);

    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private final OrderClient orderClient;

    private final ObjectMapper objectMapper;

    public BffCouponVerificationController(OrderClient orderClient, ObjectMapper objectMapper) {
        this.orderClient = orderClient;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/verify")
    @Operation(summary = "商米设备核销券码", description = "APK 传入券码和设备号，由后端保存核销记录并调用 thirdparty-service 转发智游宝。")
    @RateLimited(resource = "bff-verifier-coupon-verify")
    public ApiResponse<BffCouponVerificationResponse> verify(
            @AuthenticationPrincipal AuthenticatedVerifier verifier,
            @Valid @RequestBody BffVerifyCouponRequest request
    ) {
        log.info("bff.verifier.coupon.verify coupon={} deviceNo={} operator={}",
                maskCoupon(request.couponCode()), request.deviceNo(), verifier.username());
        try {
            return orderClient.verifyCoupon(enrichRequest(verifier, request));
        } catch (RuntimeException exception) {
            FeignException feignException = findFeignException(exception);
            if (feignException == null) {
                throw exception;
            }
            ApiResponse<BffCouponVerificationResponse> failure = upstreamFailure(
                    feignException,
                    "BFF_VERIFIER_VERIFY_FAILED",
                    "核销服务暂不可用"
            );
            log.warn("bff.verifier.coupon.verify.failed coupon={} deviceNo={} operator={} status={} code={} message={}",
                    maskCoupon(request.couponCode()),
                    request.deviceNo(),
                    verifier.username(),
                    feignException.status(),
                    failure.code(),
                    failure.message());
            return failure;
        }
    }

    @GetMapping
    @Operation(summary = "查询设备核销记录", description = "按商米设备号查询后端保存的核销记录。")
    public ApiResponse<List<BffCouponVerificationResponse>> records(
            @AuthenticationPrincipal AuthenticatedVerifier verifier,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "100") int pageSize,
            @RequestParam String deviceNo
    ) {
        log.info("bff.verifier.coupon.records deviceNo={} page={} pageSize={} operator={}",
                deviceNo, page, pageSize, verifier.username());
        try {
            return orderClient.couponVerificationRecords(page, pageSize, deviceNo);
        } catch (RuntimeException exception) {
            FeignException feignException = findFeignException(exception);
            if (feignException == null) {
                throw exception;
            }
            ApiResponse<List<BffCouponVerificationResponse>> failure = upstreamFailure(
                    feignException,
                    "BFF_VERIFIER_RECORDS_FAILED",
                    "核销记录服务暂不可用"
            );
            log.warn("bff.verifier.coupon.records.failed deviceNo={} operator={} status={} code={} message={}",
                    deviceNo,
                    verifier.username(),
                    feignException.status(),
                    failure.code(),
                    failure.message());
            return failure;
        }
    }

    private BffVerifyCouponRequest enrichRequest(AuthenticatedVerifier verifier, BffVerifyCouponRequest request) {
        return new BffVerifyCouponRequest(
                request.couponCode(),
                request.deviceNo(),
                verifier.username() + "@" + request.deviceNo()
        );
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

    private String maskCoupon(String couponCode) {
        if (couponCode == null || couponCode.length() <= 6) {
            return "***";
        }
        return couponCode.substring(0, 3) + "***" + couponCode.substring(couponCode.length() - 3);
    }
}
