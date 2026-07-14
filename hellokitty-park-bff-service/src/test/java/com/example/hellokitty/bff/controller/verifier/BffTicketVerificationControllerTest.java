package com.example.hellokitty.bff.controller.verifier;

import com.example.hellokitty.bff.client.OrderClient;
import com.example.hellokitty.bff.security.AuthenticatedVerifier;
import com.example.hellokitty.bff.verifier.BffTicketVerificationResponse;
import com.example.hellokitty.common.api.ApiResponse;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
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
}
