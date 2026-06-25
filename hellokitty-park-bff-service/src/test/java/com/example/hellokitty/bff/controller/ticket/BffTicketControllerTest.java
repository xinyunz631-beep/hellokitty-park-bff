package com.example.hellokitty.bff.controller.ticket;

import com.example.hellokitty.bff.client.AdminConfigClient;
import com.example.hellokitty.bff.miniprogram.MiniProgramPlatform;
import com.example.hellokitty.bff.security.AuthenticatedUser;
import com.example.hellokitty.bff.ticket.BffTicketRecords;
import com.example.hellokitty.common.api.ApiResponse;
import com.example.hellokitty.common.api.PageResult;
import com.example.hellokitty.common.error.BizException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BffTicketControllerTest {

    private static final Clock AFTER_DAILY_SALE_CLOCK = Clock.fixed(
            Instant.parse("2026-06-25T08:01:00Z"),
            ZoneId.of("Asia/Shanghai")
    );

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

    @Test
    void quoteShouldAllowFutureVisitDateAfterCurrentDailySaleWindow() {
        AdminConfigClient adminConfigClient = mock(AdminConfigClient.class);
        BffTicketController controller = new BffTicketController(adminConfigClient, AFTER_DAILY_SALE_CLOCK);
        when(adminConfigClient.miniProgramTicketProduct("11060"))
                .thenReturn(ApiResponse.ok(product("11060", "00:00", "16:00")));
        when(adminConfigClient.miniProgramTicketCalendar("11060", "11060_standard", "2026-06-27", "2026-06-27", 1, 50))
                .thenReturn(ApiResponse.ok(new PageResult<>(
                        1,
                        List.of(inventoryDay("2026-06-27", 100L, 1000)),
                        1,
                        50
                )));

        ApiResponse<BffTicketRecords.QuoteResponse> response = controller.quote(
                null,
                new BffTicketRecords.QuoteRequest(
                        List.of(new BffTicketRecords.QuoteItem(
                                "11060",
                                "11060_standard",
                                null,
                                "2026-06-27",
                                1,
                                Map.of()
                        )),
                        "MINI_PROGRAM",
                        null,
                        Map.of()
                )
        );

        assertThat(response.success()).isTrue();
        assertThat(response.data().payableAmountCent()).isEqualTo(100L);
        assertThat(response.data().items()).hasSize(1);
        assertThat(response.data().items().get(0).visitDate()).isEqualTo("2026-06-27");
    }

    @Test
    void quoteShouldRejectTodayAfterCurrentDailySaleWindow() {
        AdminConfigClient adminConfigClient = mock(AdminConfigClient.class);
        BffTicketController controller = new BffTicketController(adminConfigClient, AFTER_DAILY_SALE_CLOCK);
        when(adminConfigClient.miniProgramTicketProduct("11060"))
                .thenReturn(ApiResponse.ok(product("11060", "00:00", "16:00")));

        assertThatThrownBy(() -> controller.quote(
                null,
                new BffTicketRecords.QuoteRequest(
                        List.of(new BffTicketRecords.QuoteItem(
                                "11060",
                                "11060_standard",
                                null,
                                "2026-06-25",
                                1,
                                Map.of()
                        )),
                        "MINI_PROGRAM",
                        null,
                        Map.of()
                )
        )).isInstanceOf(BizException.class)
                .extracting(exception -> ((BizException) exception).code())
                .isEqualTo("BFF_TICKET_DAILY_SALE_TIME_CLOSED");
    }

    private BffTicketRecords.ProductView product(String productCode, String dailySaleStartTime, String dailySaleEndTime) {
        return new BffTicketRecords.ProductView(
                productCode,
                productCode,
                "十周年单人年卡",
                "十周年限定单人畅玩年卡",
                "annualPass",
                "annualCard",
                "single",
                "daily",
                "ANNUAL_CARD_ASSET",
                true,
                List.of("holderName", "holderPhone", "holderIdCard"),
                "singleTraveler",
                List.of("ID_CARD"),
                List.of("ID_CARD", "QR_CODE"),
                "按年卡规则入园",
                Map.of(),
                List.of(),
                List.of(),
                "hot",
                100L,
                100L,
                "daily",
                "2026-06-01 00:00",
                "2026-07-31 23:59",
                dailySaleStartTime,
                dailySaleEndTime,
                "2026-06-01",
                "2026-07-31",
                List.of(),
                "10:00-17:00",
                "Hello Kitty 乐园",
                "400-000-0000",
                "预定须知",
                "按票务规则处理",
                false,
                null,
                List.of(),
                List.of(),
                List.of("ID_CARD"),
                true,
                true,
                false,
                List.of(),
                List.of(),
                List.of(new BffTicketRecords.SkuRule(
                        productCode + "_standard",
                        productCode,
                        productCode + "_standard",
                        "标准票",
                        "成人",
                        100L,
                        100L,
                        1,
                        4,
                        "singleTraveler",
                        List.of("adult"),
                        List.of("holderName", "holderPhone", "holderIdCard"),
                        true,
                        true,
                        "",
                        "idCard",
                        true,
                        "按票务规则处理"
                )),
                "published",
                List.of("miniProgram"),
                "2026-06-01 00:00",
                "2026-07-31 23:59",
                "tester",
                "2026-06-25 15:59"
        );
    }

    private BffTicketRecords.InventoryDayView inventoryDay(String date, long price, int availableStock) {
        return new BffTicketRecords.InventoryDayView(
                "INV-" + date,
                "11060",
                "11060_standard",
                date,
                price,
                availableStock,
                0,
                0,
                availableStock,
                0,
                "published",
                "",
                "onSale",
                "",
                "tester",
                "2026-06-25 15:59"
        );
    }
}
