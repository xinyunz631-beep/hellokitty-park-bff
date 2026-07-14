package com.example.hellokitty.order.runtime.ticket;

import com.example.hellokitty.order.mapper.TicketRuntimeMapper.TicketVerificationRow;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class TicketRuntimeRepositoryVerificationStatusTest {

    @Test
    void effectiveStatusShouldUseExactRefundedFulfillmentAfterSuccessfulVerification() {
        TicketVerificationRow row = row("success", "used", "none", "REFUNDED", "PAID", "NONE");

        assertThat(TicketRuntimeRepository.effectiveVerificationStatus(row)).isEqualTo("REFUNDED");
    }

    @Test
    void effectiveStatusShouldUseRefundedOrderWhenUsedTicketInstanceWasNotUpdated() {
        TicketVerificationRow row = row("success", "used", "none", "FULFILLED", "REFUNDED", "REFUNDED");

        assertThat(TicketRuntimeRepository.effectiveVerificationStatus(row)).isEqualTo("REFUNDED");
    }

    @Test
    void effectiveStatusShouldKeepSuccessfulVerificationWhenOrderWasNotRefunded() {
        TicketVerificationRow row = row("success", "used", "none", "FULFILLED", "USED", "NONE");

        assertThat(TicketRuntimeRepository.effectiveVerificationStatus(row)).isEqualTo("SUCCESS");
    }

    private TicketVerificationRow row(
            String operationStatus,
            String ticketStatus,
            String ticketRefundStatus,
            String fulfillmentStatus,
            String orderStatus,
            String orderRefundStatus
    ) {
        return new TicketVerificationRow(
                "HKP-VERIFY-001",
                "HKP-TICKET-001",
                "HKP-ORDER-001",
                "缤纷摩天轮快速通",
                operationStatus,
                "admin@SUNMI-HKP-001",
                "SUNMI-HKP-001",
                "unused",
                "used",
                "商米设备核销",
                "商米设备核销",
                OffsetDateTime.parse("2026-07-14T15:02:19+08:00"),
                ticketStatus,
                ticketRefundStatus,
                orderStatus,
                orderRefundStatus,
                fulfillmentStatus
        );
    }
}
