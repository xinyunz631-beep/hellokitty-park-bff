package com.example.hellokitty.bff.controller.verifier;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.security.AuthenticatedVerifier;
import com.example.hellokitty.bff.verifier.BffCouponVerificationResponse;
import com.example.hellokitty.bff.verifier.BffVerifyCouponRequest;
import com.example.hellokitty.common.api.ApiResponse;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BffCouponVerificationControllerTest {

    @Test
    void verifyShouldUnwrapCircuitBreakerWrappedFeignExceptionAndReturnUpstreamMessage() {
        OrderClient orderClient = mock(OrderClient.class);
        BffCouponVerificationController controller = new BffCouponVerificationController(
                orderClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        FeignException.BadRequest upstreamException = badRequestException(
                Request.HttpMethod.POST,
                "/api/internal/coupon-verifications/verify",
                "{\"success\":false,\"code\":\"COUPON_NOT_AVAILABLE\",\"message\":\"未到游玩日，暂不可核销\",\"data\":null}"
        );
        when(orderClient.verifyCoupon(any()))
                .thenThrow(new NoFallbackAvailableException("No fallback available.", upstreamException));

        ApiResponse<BffCouponVerificationResponse> response = controller.verify(
                new AuthenticatedVerifier("HKP-ACCOUNT-001", "admin", "HKP-TOKEN-001", Instant.MAX),
                new BffVerifyCouponRequest("HKP-COUPON-20261212", "SUNMI-HKP-001", null)
        );

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("COUPON_NOT_AVAILABLE");
        assertThat(response.message()).isEqualTo("未到游玩日，暂不可核销");
    }

    @Test
    void recordsShouldUnwrapCircuitBreakerWrappedFeignExceptionAndReturnUpstreamMessage() {
        OrderClient orderClient = mock(OrderClient.class);
        BffCouponVerificationController controller = new BffCouponVerificationController(
                orderClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        FeignException.BadRequest upstreamException = badRequestException(
                Request.HttpMethod.GET,
                "/api/internal/coupon-verifications",
                "{\"success\":false,\"code\":\"COUPON_RECORDS_QUERY_INVALID\",\"message\":\"设备号不能为空\",\"data\":null}"
        );
        when(orderClient.couponVerificationRecords(1, 100, "SUNMI-HKP-001"))
                .thenThrow(new NoFallbackAvailableException("No fallback available.", upstreamException));

        ApiResponse<List<BffCouponVerificationResponse>> response = controller.records(
                new AuthenticatedVerifier("HKP-ACCOUNT-001", "admin", "HKP-TOKEN-001", Instant.MAX),
                1,
                100,
                "SUNMI-HKP-001"
        );

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("COUPON_RECORDS_QUERY_INVALID");
        assertThat(response.message()).isEqualTo("设备号不能为空");
    }

    @Test
    void verifyShouldRethrowNonFeignRuntimeException() {
        OrderClient orderClient = mock(OrderClient.class);
        BffCouponVerificationController controller = new BffCouponVerificationController(
                orderClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        when(orderClient.verifyCoupon(any())).thenThrow(new IllegalStateException("unexpected"));

        assertThatThrownBy(() -> controller.verify(
                new AuthenticatedVerifier("HKP-ACCOUNT-001", "admin", "HKP-TOKEN-001", Instant.MAX),
                new BffVerifyCouponRequest("HKP-COUPON-20261212", "SUNMI-HKP-001", null)
        ))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("unexpected");
    }

    private FeignException.BadRequest badRequestException(Request.HttpMethod method, String path, String body) {
        Request request = Request.create(method, path, Map.of(), null, StandardCharsets.UTF_8, null);
        return new FeignException.BadRequest(
                "Bad Request",
                request,
                body.getBytes(StandardCharsets.UTF_8),
                Map.of()
        );
    }
}
