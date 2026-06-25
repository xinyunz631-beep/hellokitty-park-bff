package com.example.hellokitty.bff.controller.ticket;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.ticket.BffTicketRecords;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffTicketControllerTest {

    @Test
    void calendarBatchShouldNormalizeReadonlyBatchRequest() {
        AdminConfigClient adminConfigClient = mock(AdminConfigClient.class);
        BffTicketController controller = new BffTicketController(adminConfigClient);
        AuthenticatedUser user = new AuthenticatedUser(
                "subject-1",
                MiniProgramPlatform.WECHAT,
                "external-user-1",
                "wx-app-id",
                "token-1",
                Instant.parse("2026-06-21T02:40:00Z")
        );
        BffTicketRecords.CalendarBatchResponse payload = new BffTicketRecords.CalendarBatchResponse(
                "ticket-calendar-batch-001",
                List.of(new BffTicketRecords.ProductCalendar(
                        "TICKET_001",
                        "SUCCESS",
                        "",
                        List.of(new BffTicketRecords.CalendarDay(
                                "2026-06-21",
                                6800L,
                                12,
                                "ON_SALE",
                                ""
                        ))
                ))
        );
        when(adminConfigClient.miniProgramTicketCalendarBatch(any())).thenReturn(ApiResponse.ok(payload));

        ApiResponse<BffTicketRecords.CalendarBatchResponse> response = controller.calendarBatch(
                user,
                new BffTicketRecords.CalendarBatchRequest(
                        null,
                        List.of(" TICKET_001 ", "TICKET_001", "TICKET_002"),
                        "2026-06-21",
                        "2026-06-22",
                        "2026-06-21",
                        true
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().traceId()).isEqualTo("ticket-calendar-batch-001");
        verify(adminConfigClient).miniProgramTicketCalendarBatch(argThat(request ->
                "MINI_PROGRAM".equals(request.channel())
                        && request.safeProductCodes().equals(List.of("TICKET_001", "TICKET_002"))
                        && "2026-06-21".equals(request.startDate())
                        && "2026-06-22".equals(request.endDate())
                        && Boolean.TRUE.equals(request.includeSkuInventory())
        ));
    }

    @Test
    void calendarBatchShouldRejectTooLargeDateRange() {
        AdminConfigClient adminConfigClient = mock(AdminConfigClient.class);
        BffTicketController controller = new BffTicketController(adminConfigClient);

        assertThatThrownBy(() -> controller.calendarBatch(
                null,
                new BffTicketRecords.CalendarBatchRequest(
                        "MINI_PROGRAM",
                        List.of("TICKET_001"),
                        "2026-06-01",
                        "2026-08-10",
                        "2026-06-01"
                )
        )).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("BFF_TICKET_DATE_RANGE_INVALID");
    }
}
