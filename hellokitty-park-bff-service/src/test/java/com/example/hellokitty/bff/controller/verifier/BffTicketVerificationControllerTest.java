package com.example.hellokitty.bff.controller.verifier;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.security.AuthenticatedVerifier;
import com.example.hellokitty.bff.verifier.BffTicketVerificationResponse;
import com.example.hellokitty.bff.verifier.BffVerifyCouponRequest;
import com.example.hellokitty.common.api.ApiResponse;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffTicketVerificationControllerTest {

    @Test
    void recordsShouldForwardSingleVerificationDate() {
        OrderClient orderClient = mock(OrderClient.class);
        LocalDate verificationDate = LocalDate.of(2026, 7, 14);
        BffTicketVerificationResponse record = new BffTicketVerificationResponse(
                "HKP-VERIFY-001",
                "HKP-TICKET-001",
                "缤纷摩天轮快速通",
                "SUCCESS",
                "admin@SUNMI-HKP-001",
                1_752_476_539_000L,
                "商米设备核销",
                "REFUNDED"
        );
        when(orderClient.ticketVerificationRecords(1, 100, "SUNMI-HKP-001", "2026-07-14"))
                .thenReturn(ApiResponse.ok(List.of(record)));
        BffTicketVerificationController controller = new BffTicketVerificationController(
                orderClient,
                JsonMapper.builder().findAndAddModules().build()
        );

        ApiResponse<List<BffTicketVerificationResponse>> response = controller.records(
                new AuthenticatedVerifier("HKP-ACCOUNT-001", "admin", "HKP-TOKEN-001", Instant.MAX),
                1,
                100,
                "SUNMI-HKP-001",
                verificationDate
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data()).containsExactly(record);
        verify(orderClient).ticketVerificationRecords(1, 100, "SUNMI-HKP-001", "2026-07-14");
    }

    @Test
    void verifyShouldUnwrapCircuitBreakerWrappedFeignExceptionAndReturnUpstreamMessage() {
        OrderClient orderClient = mock(OrderClient.class);
        BffTicketVerificationController controller = new BffTicketVerificationController(
                orderClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        FeignException.BadRequest upstreamException = badRequestException(
                Request.HttpMethod.POST,
                "/api/internal/ticket-verifications/verify",
                "{\"success\":false,\"code\":\"ADMIN_TICKET_INSTANCE_VERIFY_NOT_STARTED\",\"message\":\"未到游玩日，暂不可核销\",\"data\":null}"
        );
        when(orderClient.verifyTicket(any()))
                .thenThrow(new NoFallbackAvailableException("No fallback available.", upstreamException));

        ApiResponse<BffTicketVerificationResponse> response = controller.verify(
                new AuthenticatedVerifier("HKP-ACCOUNT-001", "admin", "HKP-TOKEN-001", Instant.MAX),
                new BffVerifyCouponRequest("HKP-TICKET-20261212", "SUNMI-HKP-001", null)
        );

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("ADMIN_TICKET_INSTANCE_VERIFY_NOT_STARTED");
        assertThat(response.message()).isEqualTo("未到游玩日，暂不可核销");
    }

    @Test
    void recordsShouldUnwrapCircuitBreakerWrappedFeignExceptionAndReturnUpstreamMessage() {
        OrderClient orderClient = mock(OrderClient.class);
        BffTicketVerificationController controller = new BffTicketVerificationController(
                orderClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        FeignException.BadRequest upstreamException = badRequestException(
                Request.HttpMethod.GET,
                "/api/internal/ticket-verifications",
                "{\"success\":false,\"code\":\"TICKET_RECORDS_QUERY_INVALID\",\"message\":\"查询日期不合法\",\"data\":null}"
        );
        when(orderClient.ticketVerificationRecords(1, 100, "SUNMI-HKP-001", "2026-12-10"))
                .thenThrow(new NoFallbackAvailableException("No fallback available.", upstreamException));

        ApiResponse<List<BffTicketVerificationResponse>> response = controller.records(
                new AuthenticatedVerifier("HKP-ACCOUNT-001", "admin", "HKP-TOKEN-001", Instant.MAX),
                1,
                100,
                "SUNMI-HKP-001",
                LocalDate.of(2026, 12, 10)
        );

        assertThat(response.success()).isFalse();
        assertThat(response.code()).isEqualTo("TICKET_RECORDS_QUERY_INVALID");
        assertThat(response.message()).isEqualTo("查询日期不合法");
    }

    @Test
    void verifyShouldRethrowNonFeignRuntimeException() {
        OrderClient orderClient = mock(OrderClient.class);
        BffTicketVerificationController controller = new BffTicketVerificationController(
                orderClient,
                JsonMapper.builder().findAndAddModules().build()
        );
        when(orderClient.verifyTicket(any())).thenThrow(new IllegalStateException("unexpected"));

        assertThatThrownBy(() -> controller.verify(
                new AuthenticatedVerifier("HKP-ACCOUNT-001", "admin", "HKP-TOKEN-001", Instant.MAX),
                new BffVerifyCouponRequest("HKP-TICKET-20261212", "SUNMI-HKP-001", null)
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
