package com.example.hellokitty.bff.controller.verifier;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.security.AuthenticatedVerifier;
import com.example.hellokitty.bff.verifier.BffTicketVerificationResponse;
import com.example.hellokitty.bff.verifier.BffVerifyCouponRequest;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.ratelimit.RateLimited;
import feign.FeignException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * 商米快速通票码核销 BFF 入口。
 */
@Tag(name = "BFF 商米票码核销接口", description = "商米设备以设备号作为交易员调用后端本地快速通票码核销链路")
@RestController
@RequestMapping("/api/bff/verifier/ticket-verifications")
public class BffTicketVerificationController {

    private static final Logger log = LoggerFactory.getLogger(BffTicketVerificationController.class);

    private static final ZoneId VERIFIER_ZONE = ZoneId.of("Asia/Shanghai");

    private static final TypeReference<Map<String, Object>> JSON_MAP_TYPE = new TypeReference<>() {
    };

    private final OrderClient orderClient;

    private final ObjectMapper objectMapper;

    public BffTicketVerificationController(OrderClient orderClient, ObjectMapper objectMapper) {
        this.orderClient = orderClient;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/verify")
    @Operation(summary = "商米设备核销票码", description = "APK 传入快速通票码和设备号，由后端核销本地票码并同步本地订单履约状态。")
    @RateLimited(resource = "bff-verifier-ticket-verify")
    public ApiResponse<BffTicketVerificationResponse> verify(
            @AuthenticationPrincipal AuthenticatedVerifier verifier,
            @Valid @RequestBody BffVerifyCouponRequest request
    ) {
        log.info("bff.verifier.ticket.verify ticketNo={} deviceNo={} operator={}",
                maskTicketCode(request.couponCode()), request.deviceNo(), verifier.username());
        try {
            return orderClient.verifyTicket(enrichRequest(verifier, request));
        } catch (RuntimeException exception) {
            FeignException feignException = findFeignException(exception);
            if (feignException == null) {
                throw exception;
            }
            ApiResponse<BffTicketVerificationResponse> failure = upstreamFailure(
                    feignException,
                    "BFF_VERIFIER_TICKET_VERIFY_FAILED",
                    "票码核销服务暂不可用"
            );
            log.warn("bff.verifier.ticket.verify.failed ticketNo={} deviceNo={} operator={} status={} code={} message={}",
                    maskTicketCode(request.couponCode()),
                    request.deviceNo(),
                    verifier.username(),
                    feignException.status(),
                    failure.code(),
                    failure.message());
            return failure;
        }
    }

    @GetMapping
    @Operation(
            summary = "查询设备票码核销记录",
            description = "按商米设备号和单日查询快速通票码核销记录，并返回结合退款终态计算的当前有效状态。"
    )
    public ApiResponse<List<BffTicketVerificationResponse>> records(
            @AuthenticationPrincipal AuthenticatedVerifier verifier,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "100") int pageSize,
            @RequestParam String deviceNo,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate verificationDate
    ) {
        LocalDate targetDate = verificationDate == null ? LocalDate.now(VERIFIER_ZONE) : verificationDate;
        log.info("bff.verifier.ticket.records deviceNo={} verificationDate={} page={} pageSize={} operator={}",
                deviceNo, targetDate, page, pageSize, verifier.username());
        try {
            return orderClient.ticketVerificationRecords(page, pageSize, deviceNo, targetDate.toString());
        } catch (RuntimeException exception) {
            FeignException feignException = findFeignException(exception);
            if (feignException == null) {
                throw exception;
            }
            ApiResponse<List<BffTicketVerificationResponse>> failure = upstreamFailure(
                    feignException,
                    "BFF_VERIFIER_TICKET_RECORDS_FAILED",
                    "票码核销记录服务暂不可用"
            );
            log.warn("bff.verifier.ticket.records.failed deviceNo={} verificationDate={} operator={} status={} code={} message={}",
                    deviceNo,
                    targetDate,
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

    private String maskTicketCode(String ticketCode) {
        if (ticketCode == null || ticketCode.length() <= 6) {
            return "***";
        }
        return ticketCode.substring(0, 3) + "***" + ticketCode.substring(ticketCode.length() - 3);
    }
}
